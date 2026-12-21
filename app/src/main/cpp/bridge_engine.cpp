#include "bridge_engine.h"

#include <fcntl.h>
#include <poll.h>
#include <sys/epoll.h>
#include <sys/eventfd.h>
#include <sys/ioctl.h>
#include <sys/resource.h>
#include <sys/syscall.h>
#include <unistd.h>

#include <cerrno>
#include <cstdio>
#include <cstring>

#include "ds4_profile.h"
#include "evdev_scanner.h"
#include "translator.h"
#include "uinput_device.h"

namespace ds4x {
namespace {

constexpr uint32_t kTagDs4 = 0;
constexpr uint32_t kTagUinput = 1;
constexpr uint32_t kTagStop = 2;

class FdGuard {
public:
    explicit FdGuard(int fd) : fd_(fd) {}
    ~FdGuard() { if (fd_ >= 0) close(fd_); }
    FdGuard(const FdGuard&) = delete;
    FdGuard& operator=(const FdGuard&) = delete;
private:
    int fd_;
};

// Repassa a vibração pedida ao controle virtual para o motor do DS4 (EVIOCSFF + EV_FF).
class Ds4RumbleRelay final : public RumbleSink {
public:
    Ds4RumbleRelay(int fd, bool supported) : fd_(fd), supported_(supported) {}

    ~Ds4RumbleRelay() override {
        if (id_ >= 0) {
            writeFf(0);
            ioctl(fd_, EVIOCRMFF, id_);
        }
    }

    void onRumblePlay(uint16_t strong, uint16_t weak, uint16_t lengthMs) override {
        if (!supported_) return;
        ff_effect e;
        std::memset(&e, 0, sizeof(e));
        e.type = FF_RUMBLE;
        e.id = static_cast<int16_t>(id_);
        e.u.rumble.strong_magnitude = strong;
        e.u.rumble.weak_magnitude = weak;
        e.replay.length = lengthMs != 0 ? lengthMs : 0xFFFF;  // 0 = "infinito": usa o máximo (u16)
        if (ioctl(fd_, EVIOCSFF, &e) < 0) {
            LOGW("EVIOCSFF falhou: %s", std::strerror(errno));
            return;
        }
        id_ = e.id;
        writeFf(1);
        active_ = true;
    }

    void onRumbleStop() override {
        if (id_ >= 0) writeFf(0);
        active_ = false;
    }

    bool active() const { return active_; }

private:
    void writeFf(int32_t value) {
        input_event ev;
        std::memset(&ev, 0, sizeof(ev));
        ev.type = EV_FF;
        ev.code = static_cast<uint16_t>(id_);
        ev.value = value;
        ssize_t r = write(fd_, &ev, sizeof(ev));
        (void)r;
    }

    int fd_;
    bool supported_;
    int id_ = -1;
    bool active_ = false;
};

const char* stateName(int s) {
    switch (static_cast<EngineState>(s)) {
        case EngineState::Stopped: return "stopped";
        case EngineState::WaitingForDs4: return "waiting_ds4";
        case EngineState::Running: return "running";
        default: return "error";
    }
}

const char* busName(uint16_t bus) {
    return bus == BUS_BLUETOOTH ? "bluetooth" : (bus == BUS_USB ? "usb" : "other");
}

}  // namespace

BridgeEngine& BridgeEngine::instance() {
    static BridgeEngine engine;
    return engine;
}

BridgeEngine::~BridgeEngine() { stop(); }

bool BridgeEngine::start() {
    std::lock_guard<std::mutex> lk(lifecycle_);
    if (active_.load()) return true;

    stopFd_ = eventfd(0, EFD_CLOEXEC | EFD_NONBLOCK);
    if (stopFd_ < 0) {
        setError(std::string("eventfd falhou: ") + std::strerror(errno));
        return false;
    }
    stopRequested_.store(false);
    clearError();
    latencyLastUs_.store(0);
    latencyMaxUs_.store(0);
    eventsOut_.store(0);
    active_.store(true);
    thread_ = std::thread([this] { threadMain(); });
    return true;
}

void BridgeEngine::stop() {
    std::lock_guard<std::mutex> lk(lifecycle_);
    if (!active_.load()) return;
    stopRequested_.store(true);
    const uint64_t one = 1;
    ssize_t r = write(stopFd_, &one, sizeof(one));
    (void)r;
    if (thread_.joinable()) thread_.join();
    close(stopFd_);
    stopFd_ = -1;
    active_.store(false);
}

void BridgeEngine::setConfig(float dzLeft, float dzRight, uint32_t flags, int32_t profile) {
    auto clampDz = [](float v) { return v < 0.0f ? 0.0f : (v > 0.95f ? 0.95f : v); };
    dzLeft_.store(clampDz(dzLeft));
    dzRight_.store(clampDz(dzRight));
    flags_.store(flags);
    profileOverride_.store(profile < 0 || profile > 2 ? 0 : profile);
}

bool BridgeEngine::readState(int32_t* out9) const {
    for (int i = 0; i < 9; ++i) out9[i] = pub_[i].load(std::memory_order_relaxed);
    return state_.load() == static_cast<int>(EngineState::Running);
}

void BridgeEngine::publish(const XboxState& s) {
    pub_[0].store(s.axis[0], std::memory_order_relaxed);
    pub_[1].store(s.axis[1], std::memory_order_relaxed);
    pub_[2].store(s.axis[2], std::memory_order_relaxed);
    pub_[3].store(s.axis[3], std::memory_order_relaxed);
    pub_[4].store(s.lt, std::memory_order_relaxed);
    pub_[5].store(s.rt, std::memory_order_relaxed);
    pub_[6].store(s.hatX, std::memory_order_relaxed);
    pub_[7].store(s.hatY, std::memory_order_relaxed);
    pub_[8].store(s.buttons, std::memory_order_relaxed);
}

void BridgeEngine::setError(const std::string& msg) {
    LOGE("%s", msg.c_str());
    {
        std::lock_guard<std::mutex> lk(mu_);
        lastError_ = msg;
    }
    setState(EngineState::Error);
}

void BridgeEngine::clearError() {
    std::lock_guard<std::mutex> lk(mu_);
    lastError_.clear();
}

void BridgeEngine::setDevice(const Ds4Info* info, bool virtualCreated) {
    std::lock_guard<std::mutex> lk(mu_);
    deviceValid_ = info != nullptr;
    if (info) device_ = *info; else device_ = Ds4Info{};
    virtualCreated_ = virtualCreated;
    if (!info) rumbleActive_ = false;
}

bool BridgeEngine::waitStop(int timeoutMs) {
    pollfd p{};
    p.fd = stopFd_;
    p.events = POLLIN;
    const int r = poll(&p, 1, timeoutMs);
    return r > 0 || stopRequested_.load();
}

void BridgeEngine::threadMain() {
    // Prioridade maior (melhor esforço: o uid shell pode não ter permissão para reduzir o nice).
    if (setpriority(PRIO_PROCESS, static_cast<id_t>(syscall(SYS_gettid)), -10) != 0) {
        LOGD("setpriority(-10) negado: %s", std::strerror(errno));
    }

    while (!stopRequested_.load()) {
        Ds4Info info;
        int fd = -1;
        if (!Ds4Scanner::scan(info, fd)) {
            clearError();
            setState(EngineState::WaitingForDs4);
            if (waitStop(400)) break;
            continue;
        }
        LOGI("DS4 encontrado: %s (%s) em %s [%s]", info.name.c_str(), info.uniq.c_str(),
             info.path.c_str(), profileDef(info.profile).name);
        runSession(info, fd);
    }

    setDevice(nullptr, false);
    setState(EngineState::Stopped);
}

void BridgeEngine::runSession(Ds4Info info, int ds4Fd) {
    FdGuard ds4Guard(ds4Fd);

    const auto forced = static_cast<Ds4Profile>(profileOverride_.load());
    if (forced != Ds4Profile::Auto) {
        info.profile = forced;
        Ds4Scanner::loadRanges(ds4Fd, info);
    }

    // 1) Cria o controle virtual ANTES de sequestrar o DS4: se falhar, o DS4 segue normal.
    UinputDevice uin;
    std::string err;
    if (!uin.create(err)) {
        setError(err);
        waitStop(1500);
        return;
    }

    // 2) Sequestro exclusivo do DS4.
    if (ioctl(ds4Fd, EVIOCGRAB, 1) < 0) {
        setError(std::string("EVIOCGRAB falhou em ") + info.path + ": " + std::strerror(errno));
        waitStop(1500);
        return;
    }
    int clk = CLOCK_MONOTONIC;  // permite medir a latência kernel -> write
    ioctl(ds4Fd, EVIOCSCLOCKID, &clk);

    Translator tr;
    tr.begin(info);
    tr.resync(ds4Fd);
    Ds4RumbleRelay rumble(ds4Fd, info.canRumble);

    const int ep = epoll_create1(EPOLL_CLOEXEC);
    if (ep < 0) {
        setError(std::string("epoll_create1 falhou: ") + std::strerror(errno));
        ioctl(ds4Fd, EVIOCGRAB, 0);
        return;
    }
    FdGuard epGuard(ep);
    auto addFd = [&](int f, uint32_t tag) {
        epoll_event e{};
        e.events = EPOLLIN;
        e.data.u32 = tag;
        return epoll_ctl(ep, EPOLL_CTL_ADD, f, &e) == 0;
    };
    if (!addFd(ds4Fd, kTagDs4) || !addFd(uin.fd(), kTagUinput) || !addFd(stopFd_, kTagStop)) {
        setError(std::string("epoll_ctl falhou: ") + std::strerror(errno));
        ioctl(ds4Fd, EVIOCGRAB, 0);
        return;
    }

    clearError();
    setDevice(&info, true);
    setState(EngineState::Running);
    latencyMaxUs_.store(0);

    input_event in[64];
    input_event out[Translator::kMaxOutputEvents];
    bool dropped = false;

    auto flushAndEmit = [&](const input_event& syn) -> bool {
        const Translator::Config cfg{dzLeft_.load(std::memory_order_relaxed),
                                     dzRight_.load(std::memory_order_relaxed),
                                     flags_.load(std::memory_order_relaxed)};
        const size_t n = tr.flush(cfg, out, Translator::kMaxOutputEvents);
        publish(tr.state());
        if (n == 0) return true;
        const bool ok = uin.emit(out, n);
        const int64_t evUs = static_cast<int64_t>(syn.input_event_sec) * 1000000 + syn.input_event_usec;
        const int64_t lat = nowMonotonicUs() - evUs;
        if (lat >= 0 && lat < 10000000) {
            latencyLastUs_.store(lat, std::memory_order_relaxed);
            if (lat > latencyMaxUs_.load(std::memory_order_relaxed)) {
                latencyMaxUs_.store(lat, std::memory_order_relaxed);
            }
        }
        eventsOut_.fetch_add(static_cast<int64_t>(n), std::memory_order_relaxed);
        return ok;
    };

    // Estado inicial (neutro/atual) para o controle virtual.
    input_event zero{};
    flushAndEmit(zero);

    auto pumpDs4 = [&]() -> bool {
        const ssize_t r = read(ds4Fd, in, sizeof(in));
        if (r < 0) return errno == EAGAIN || errno == EINTR;
        if (r == 0) return false;
        const size_t count = static_cast<size_t>(r) / sizeof(input_event);
        for (size_t i = 0; i < count; ++i) {
            const input_event& ev = in[i];
            if (ev.type == EV_SYN && ev.code == SYN_DROPPED) {
                dropped = true;
                continue;
            }
            if (dropped) {
                if (ev.type == EV_SYN && ev.code == SYN_REPORT) {
                    dropped = false;
                    tr.resync(ds4Fd);
                    if (!flushAndEmit(ev)) return false;
                }
                continue;
            }
            tr.onEvent(ev);
            if (ev.type == EV_SYN && ev.code == SYN_REPORT) {
                if (!flushAndEmit(ev)) return false;
            }
        }
        return true;
    };

    bool running = true;
    while (running) {
        epoll_event evs[3];
        const int n = epoll_wait(ep, evs, 3, -1);
        if (n < 0) {
            if (errno == EINTR) continue;
            break;
        }
        bool ds4Ready = false, ds4Gone = false, ffReady = false;
        for (int i = 0; i < n; ++i) {
            switch (evs[i].data.u32) {
                case kTagStop: running = false; break;
                case kTagUinput: ffReady = true; break;
                default:
                    if (evs[i].events & EPOLLIN) ds4Ready = true;
                    if (evs[i].events & (EPOLLERR | EPOLLHUP)) ds4Gone = true;
            }
        }
        if (!running) break;
        if (ds4Ready && !pumpDs4()) break;
        if (ds4Gone) break;
        if (ffReady) {
            uin.serviceFf(rumble);
            std::lock_guard<std::mutex> lk(mu_);
            rumbleActive_ = rumble.active();
        }
    }

    LOGI("Sessao encerrada (%s)", stopRequested_.load() ? "parada solicitada" : "DS4 desconectado");
    rumble.onRumbleStop();
    ioctl(ds4Fd, EVIOCGRAB, 0);
    setDevice(nullptr, false);
    // uin, rumble, epGuard e ds4Guard são liberados aqui (destrói o controle virtual).
}

std::string BridgeEngine::statusJson() {
    std::lock_guard<std::mutex> lk(mu_);
    const int st = state_.load();
    char num[96];
    std::string j = "{";
    std::snprintf(num, sizeof(num), "\"state\":%d,", st);
    j += num;
    j += std::string("\"stateName\":\"") + stateName(st) + "\",";
    j += std::string("\"ds4Connected\":") + (deviceValid_ ? "true" : "false") + ",";
    j += "\"ds4Name\":\"" + jsonEscape(device_.name) + "\",";
    j += "\"ds4Path\":\"" + jsonEscape(device_.path) + "\",";
    j += "\"ds4Uniq\":\"" + jsonEscape(device_.uniq) + "\",";
    j += std::string("\"ds4Bus\":\"") + (deviceValid_ ? busName(device_.bustype) : "") + "\",";
    j += std::string("\"profile\":\"") + (deviceValid_ ? profileDef(device_.profile).name : "") + "\",";
    j += std::string("\"virtualCreated\":") + (virtualCreated_ ? "true" : "false") + ",";
    j += std::string("\"rumbleSupported\":") + (deviceValid_ && device_.canRumble ? "true" : "false") + ",";
    j += std::string("\"rumbleActive\":") + (rumbleActive_ ? "true" : "false") + ",";
    j += "\"error\":\"" + jsonEscape(lastError_) + "\",";
    std::snprintf(num, sizeof(num), "\"latencyLastUs\":%lld,", static_cast<long long>(latencyLastUs_.load()));
    j += num;
    std::snprintf(num, sizeof(num), "\"latencyMaxUs\":%lld,", static_cast<long long>(latencyMaxUs_.load()));
    j += num;
    std::snprintf(num, sizeof(num), "\"events\":%lld}", static_cast<long long>(eventsOut_.load()));
    j += num;
    return j;
}

std::string BridgeEngine::probeJson() { return Ds4Scanner::probeJson(); }

}  // namespace ds4x
