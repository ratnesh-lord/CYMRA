cmake_minimum_required(VERSION 3.22.1)
project(fable_dsp LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

set(FABLE_DSP_SOURCES
    biquad/BiquadFilter.cpp
    equalizer/ParametricEq.cpp
    saturation/Saturation.cpp
    stereo/StereoProcessor.cpp
    reverb/ReverbProcessor.cpp
    compressor/Compressor.cpp
    limiter/Limiter.cpp
    analyzer/FftAnalyzer.cpp
    DspEngine.cpp
    fable_dsp_jni.cpp
)

add_library(fable_dsp SHARED ${FABLE_DSP_SOURCES})

target_include_directories(fable_dsp PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})

target_compile_options(fable_dsp PRIVATE
    -O3
    -ffast-math
    -Wall
    -Wextra
)

find_library(log-lib log)
target_link_libraries(fable_dsp ${log-lib} m)
