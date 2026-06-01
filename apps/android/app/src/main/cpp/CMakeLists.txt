cmake_minimum_required(VERSION 3.18)
project(dover_solver)

find_library(log-lib log)
find_library(android-lib android)

add_library(dover_solver SHARED dover_solver.cpp)

target_compile_features(dover_solver PRIVATE cxx_std_17)

target_link_libraries(dover_solver PRIVATE ${log-lib} ${android-lib})
