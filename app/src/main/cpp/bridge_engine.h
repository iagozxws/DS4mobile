#pragma once

#include <atomic>
#include <mutex>
#include <string>
#include <thread>

#include "common.h"

namespace ds4x {

enum class EngineState : int { Stopped = 0, WaitingForDs4 = 1, Running = 2, Error = 3 };

class BridgeEngine {
public:
    static BridgeEngine& instance();
    ~BridgeEngine();

    bool start();
    void stop();
    bool isRunning() const { return active_.load(); }

    // flags: kFlag*; profile: 0=auto, 1=hid-sony, 2=hid-generic
    void setConfig(float deadzoneLeft, float deadzoneRight, uint32_t flags, int32_t profile);

    // out9 = [LX, LY, RX, RY, LT, RT, hatX, hatY, buttonsMask] (estado já traduzido p/ Xbox)
    bool readState(int32_t* out9) const;

    std::string statusJson();
    std::string probeJson();

private:
    BridgeEngine() = default;

    void threadMain();
    void runSession(Ds4Info info, int ds4Fd);
    bool waitStop(int timeoutMs);

    void setState(EngineState s) { state_.store(static_cast<int>(s)); }
    void setError(const std::string& msg);
    void clearError();
    void setDevice(const Ds4Info* info, bool virtualCreated);
    void publish(const XboxState& s);

    std::mutex lifecycle_;
    std::thread thread_;
    std::atomic<bool> active_{false};
    std::atomic<bool> stopRequested_{false};
    int stopFd_ = -1;

    std::atomic<int> state_{static_cast<int>(EngineState::Stopped)};
    std::atomic<float> dzLeft_{0.10f};
    std::atomic<float> dzRight_{0.10f};
    std::atomic<uint32_t> flags_{0};
    std::atomic<int32_t> profileOverride_{0};

    std::atomic<int32_t> pub_[9] = {};
    std::atomic<int64_t> latencyLastUs_{0};
    std::atomic<int64_t> latencyMaxUs_{0};
    std::atomic<int64_t> eventsOut_{0};

    std::mutex mu_;  // protege os campos abaixo
    std::string lastError_;
    Ds4Info device_;
    bool deviceValid_ = false;
    bool virtualCreated_ = false;
    bool rumbleActive_ = false;
};

}  // namespace ds4x
