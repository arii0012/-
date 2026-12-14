cmake_minimum_required(VERSION 3.16)
project(RugSim LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Совместимость со старыми CMakeLists зависимостей (glad, glm и т.д.)
if(POLICY CMP0000)
  # ничего
endif()
set(CMAKE_POLICY_VERSION_MINIMUM "3.5")

include(FetchContent)

# ---------- GLFW ----------
FetchContent_Declare(
  glfw
  GIT_REPOSITORY https://github.com/glfw/glfw.git
  GIT_TAG        3.4
)
set(GLFW_BUILD_DOCS     OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL        OFF CACHE BOOL "" FORCE)
FetchContent_MakeAvailable(glfw)

# ---------- GLAD ----------
FetchContent_Declare(
  glad
  GIT_REPOSITORY https://github.com/Dav1dde/glad.git
  GIT_TAG        v0.1.36
)
FetchContent_MakeAvailable(glad)

# ---------- Dear ImGui ----------
FetchContent_Declare(
  imgui
  GIT_REPOSITORY https://github.com/ocornut/imgui.git
  GIT_TAG        v1.91.0
)
FetchContent_MakeAvailable(imgui)

# ---------- GLM ----------
FetchContent_Declare(
  glm
  GIT_REPOSITORY https://github.com/g-truc/glm.git
  GIT_TAG        1.0.1
)
FetchContent_MakeAvailable(glm)

# ---------- stb (header-only) ----------
FetchContent_Declare(
  stb
  GIT_REPOSITORY https://github.com/nothings/stb.git
  GIT_TAG        master
)
FetchContent_MakeAvailable(stb)

# ---------- ImGui static lib ----------
add_library(imgui_lib STATIC
  ${imgui_SOURCE_DIR}/imgui.cpp
  ${imgui_SOURCE_DIR}/imgui_draw.cpp
  ${imgui_SOURCE_DIR}/imgui_tables.cpp
  ${imgui_SOURCE_DIR}/imgui_widgets.cpp
  ${imgui_SOURCE_DIR}/backends/imgui_impl_glfw.cpp
  ${imgui_SOURCE_DIR}/backends/imgui_impl_opengl3.cpp
)
target_include_directories(imgui_lib PUBLIC
  ${imgui_SOURCE_DIR}
  ${imgui_SOURCE_DIR}/backends
)
target_link_libraries(imgui_lib PUBLIC glfw)

# ---------- Executable ----------
add_executable(rug_sim main.cpp)

target_include_directories(rug_sim PRIVATE
  ${glad_SOURCE_DIR}/include
  ${glm_SOURCE_DIR}
  ${stb_SOURCE_DIR}
)

target_link_libraries(rug_sim PRIVATE
  glfw
  glad
  imgui_lib
)

if(WIN32)
  target_link_libraries(rug_sim PRIVATE opengl32 gdi32 shell32 ole32 comdlg32 dwmapi)
endif()

if(MSVC)
  target_compile_options(rug_sim PRIVATE /W3 /O2 /utf-8)
else()
  target_compile_options(rug_sim PRIVATE -O2 -Wall)
endif()

set_target_properties(rug_sim PROPERTIES
  RUNTIME_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR}
)

# Копируем иконку рядом с exe
add_custom_command(TARGET rug_sim POST_BUILD
  COMMAND ${CMAKE_COMMAND} -E copy_if_different
    "${CMAKE_SOURCE_DIR}/icon.ico"
    "$<TARGET_FILE_DIR:rug_sim>/icon.ico"
  COMMENT "Copy icon.ico"
)
