cmake_minimum_required(VERSION 3.22)
project(nsr_runtime_core VERSION 0.2.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(nsr_core STATIC
    native/core/runtime_coordinator.cpp
)
set_target_properties(nsr_core PROPERTIES POSITION_INDEPENDENT_CODE ON)
target_include_directories(nsr_core PUBLIC native)
target_compile_options(nsr_core PRIVATE
    $<$<CXX_COMPILER_ID:GNU,Clang>:-Wall;-Wextra;-Wpedantic;-Werror>
)

if(ANDROID)
    add_library(nsr_android SHARED
        native/android/jni_bridge.cpp
    )
    find_library(VULKAN_LIBRARY vulkan)
    if(VULKAN_LIBRARY)
        target_link_libraries(nsr_android PRIVATE ${VULKAN_LIBRARY})
        target_compile_definitions(nsr_android PRIVATE NSR_HAS_VULKAN=1)
    endif()
    target_link_libraries(nsr_android PRIVATE nsr_core)
    target_compile_options(nsr_android PRIVATE
        $<$<CXX_COMPILER_ID:GNU,Clang>:-Wall;-Wextra;-Wpedantic;-Werror>
    )
else()
    add_executable(nsr-runtime-check native/launcher/main.cpp)
    target_link_libraries(nsr-runtime-check PRIVATE nsr_core)

    enable_testing()
    add_executable(nsr-core-tests tests/runtime_coordinator_test.cpp)
    target_link_libraries(nsr-core-tests PRIVATE nsr_core)
    add_test(NAME nsr-core-tests COMMAND nsr-core-tests)
endif()
