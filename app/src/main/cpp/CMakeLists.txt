cmake_minimum_required(VERSION 3.22.1)
project(ds4bridge LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(ds4bridge SHARED
    bridge_jni.cpp
    bridge_engine.cpp
    evdev_scanner.cpp
    uinput_device.cpp
    translator.cpp
    ds4_profile.cpp
)

target_compile_options(ds4bridge PRIVATE
    -Wall -Wextra -Werror=format-security
    -O3 -fvisibility=hidden -fno-exceptions -fno-rtti
)

target_link_options(ds4bridge PRIVATE -Wl,--gc-sections)
target_link_libraries(ds4bridge PRIVATE log)
