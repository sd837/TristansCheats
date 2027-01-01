cmake_minimum_required(VERSION 3.22.1)
project(tristan)

add_library(
    tristan
    SHARED
    native-lib.cpp
)

target_compile_features(tristan PRIVATE cxx_std_17)

find_library(log-lib log)
target_link_libraries(tristan ${log-lib})
