cmake_minimum_required(VERSION 3.22.1)
project(autotune_mobile)
add_library(skato STATIC IMPORTED)
set_target_properties(skato PROPERTIES IMPORTED_LOCATION "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/${ANDROID_ABI}/libautotune_android.a")
add_library(vocal SHARED engine.cpp)
target_link_libraries(vocal PRIVATE skato aaudio log dl m)

add_library(autotune_pcm SHARED pcm_host.cpp pcm_jni.cpp)
target_link_libraries(autotune_pcm PRIVATE skato log dl m)
