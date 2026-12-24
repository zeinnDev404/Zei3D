cmake_minimum_required(VERSION 3.22.1)
project(zei3d LANGUAGES CXX)

add_library(zei3d SHARED
    src/Mesh/Cube.cpp
    src/JniBridge.cpp
)

target_include_directories(zei3d PRIVATE include)
target_compile_features(zei3d PRIVATE cxx_std_20)
target_compile_options(zei3d PRIVATE -Wall -Wextra -Werror=return-type)
