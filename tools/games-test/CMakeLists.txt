# Games' native core (app/src/main/cpp/games_core.c + mGBA) built for the desktop, to test it
# without Android: see run.sh.
cmake_minimum_required(VERSION 3.22.1)
project(gamestest C)
set(ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../..)
# mGBA still says cmake_minimum_required(VERSION 3.1), which CMake 4 refuses.
set(CMAKE_POLICY_VERSION_MINIMUM 3.5)
set(LIBMGBA_ONLY ON)
add_subdirectory(${ROOT}/third-party/mgba mgba EXCLUDE_FROM_ALL)
add_executable(gamestest ${ROOT}/app/src/main/cpp/games_core.c main.c)
target_include_directories(gamestest PRIVATE ${ROOT}/app/src/main/cpp)
target_link_libraries(gamestest mgba m)
