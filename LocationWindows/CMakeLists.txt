cmake_minimum_required(VERSION 3.25)
project(G5WeatherLocationWindows LANGUAGES CXX)

# Build the Windows location helper
add_executable(LocationWindows WIN32 LocationWindows.cpp)
target_compile_features(LocationWindows PRIVATE cxx_std_20)
set_property(TARGET LocationWindows PROPERTY MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
target_compile_definitions(LocationWindows PRIVATE UNICODE _UNICODE)
target_link_libraries(LocationWindows PRIVATE windowsapp)

# Save the executable in the bin folder
set_target_properties(LocationWindows PROPERTIES RUNTIME_OUTPUT_DIRECTORY "${CMAKE_CURRENT_SOURCE_DIR}/../bin")
foreach(configuration DEBUG RELEASE RELWITHDEBINFO MINSIZEREL)
    set_target_properties(LocationWindows PROPERTIES "RUNTIME_OUTPUT_DIRECTORY_${configuration}" "${CMAKE_CURRENT_SOURCE_DIR}/../bin")
endforeach()
