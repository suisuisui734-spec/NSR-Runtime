cmake_minimum_required(VERSION 3.22)
project(nsr_runtime_core VERSION 0.1.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(nsr_core
    native/core/runtime_coordinator.cpp
)
target_include_directories(nsr_core PUBLIC native)
target_compile_options(nsr_core PRIVATE
    $<$<CXX_COMPILER_ID:GNU,Clang>:-Wall;-Wextra;-Wpedantic;-Werror>
)

add_executable(nsr-runtime-check native/launcher/main.cpp)
target_link_libraries(nsr-runtime-check PRIVATE nsr_core)

enable_testing()
add_executable(nsr-core-tests tests/runtime_coordinator_test.cpp)
target_link_libraries(nsr-core-tests PRIVATE nsr_core)
add_test(NAME nsr-core-tests COMMAND nsr-core-tests)
