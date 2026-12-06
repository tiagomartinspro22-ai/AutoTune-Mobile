cmake_minimum_required(VERSION 3.22.1)
project(autotune_mobile)
add_library(vocal SHARED engine.cpp)
target_link_libraries(vocal PRIVATE aaudio log)
