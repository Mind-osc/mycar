# myCar Games: mGBA (third-party/mgba, MPL-2.0) built as a static library inside our own
# shared library, with the JNI bridge.
cmake_minimum_required(VERSION 3.22.1)
project(mycargames C)

set(MGBA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../third-party/mgba)
# Only the Game Boy and Game Boy Advance cores: no frontends, no optional libraries.
# mGBA still says cmake_minimum_required(VERSION 3.1), which CMake 4 refuses.
set(CMAKE_POLICY_VERSION_MINIMUM 3.5)
set(LIBMGBA_ONLY ON)
set(M_CORE_GB ON)
set(M_CORE_GBA ON)
add_subdirectory(${MGBA_DIR} mgba EXCLUDE_FROM_ALL)

add_library(mycargames SHARED games_core.c games_jni.c)
target_link_libraries(mycargames mgba jnigraphics log)
# 16 KB pages (Android 15+).
target_link_options(mycargames PRIVATE "-Wl,-z,max-page-size=16384")
