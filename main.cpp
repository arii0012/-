// RugSim — интерактивный 3D-ковёр
// C++17 + OpenGL 3.3 Core + Dear ImGui + WinAPI (Windows)

#define GLFW_INCLUDE_NONE
#define GLFW_EXPOSE_NATIVE_WIN32
#include <glad/glad.h>
#include <GLFW/glfw3.h>
#include <GLFW/glfw3native.h>

#include <imgui.h>
#include <imgui_impl_glfw.h>
#include <imgui_impl_opengl3.h>

#include <glm/glm.hpp>
#include <glm/gtc/matrix_transform.hpp>
#include <glm/gtc/type_ptr.hpp>

#define STB_IMAGE_IMPLEMENTATION
#include <stb_image.h>

#include <windows.h>
#include <shellapi.h>
#include <commdlg.h>
#include <dwmapi.h>

#include <vector>
#include <string>
#include <fstream>
#include <cmath>
#include <algorithm>
#include <cstring>
#include <iostream>
#include <cstdlib>
#include <cstdio>

// ===================== Константы =====================
constexpr int   NXC        = 40;
constexpr int   NYC        = 30;
constexpr int   NXR        = 96;
constexpr int   NYR        = 72;
constexpr float FOCAL      = 2500.f;
constexpr float GRAVITY    = 0.32f;
constexpr float LIFT       = 75.f;
constexpr int   ITERATIONS = 8;
constexpr float THICKNESS  = 4.f;

// ===================== Структуры =====================
struct Particle {
    glm::vec3 pos;
    glm::vec3 prev;
    glm::vec3 rest;
};

struct Spring {
    int   a, b;
    float rest;
    float k;
};

// Действия, на которые можно назначить клавиши
enum HotAction {
    ACT_TOGGLE_SETTINGS = 0,
    ACT_FLATTEN,
    ACT_CRUMPLE,
    ACT_SHAKE,
    ACT_RESET_POS,
    ACT_PAUSE,
    ACT_CYCLE_SHAPE,
    ACT_COUNT
};

const char* HotActionNames[ACT_COUNT] = {
    "Открыть настройки",
    "Расправить ковёр",
    "Скомкать",
    "Встряхнуть",
    "Сбросить позицию",
    "Пауза физики",
    "Сменить форму"
};

struct AppConfig {
    int   placement   = 3;          // 0 WorkerW, 1 Browser, 2 Attach, 3 AlwaysOnTop, 4 Taskbar
    int   shape       = 0;          // 0 rect, 1 oval, 2 circle, 3 wavy
    int   preset      = 0;
    float scaleX      = 1.0f;
    float scaleY      = 1.0f;
    glm::vec3 colorFilter{1.f, 1.f, 1.f};
    float pileDensity = 0.65f;
    float softness    = 0.5f;
    float fringeLen   = 0.12f;
    float shadowAlpha = 0.4f;
    float gravity     = GRAVITY;
    float stiffness   = 1.0f;
    float friction    = 0.78f;
    float liftHeight  = LIFT;
    float foldMemory  = 0.25f;
    bool  showSettings = false;
    bool  physicsPaused = false;
    char  texturePath[260]{};

    // Горячие клавиши (GLFW_KEY_*, 0 = отключено)
    int hotkeys[ACT_COUNT] = {
        GLFW_KEY_F1,     // настройки
        GLFW_KEY_R,      // расправить
        GLFW_KEY_C,      // скомкать
        GLFW_KEY_V,      // встряхнуть
        GLFW_KEY_HOME,   // сброс позиции
        GLFW_KEY_SPACE,  // пауза
        GLFW_KEY_TAB     // смена формы
    };
};

// ===================== Глобальные =====================
GLFWwindow*              gWindow   = nullptr;
HWND                     gHwnd     = nullptr;
NOTIFYICONDATAW          gNid{};
bool                     gRunning  = true;

AppConfig                gCfg;
std::vector<Particle>    gParticles;
std::vector<Spring>      gSprings;
std::vector<int>         gBendIds;
std::vector<float>       gOrigRestLen;

GLuint gVao = 0, gVbo = 0, gEbo = 0;
GLuint gProgram = 0;
GLuint gTexId = 0;
std::vector<float>       gVertices;
std::vector<unsigned>    gIndices;
int                      gIndexCount = 0;

bool                     gGrabbing = false;
int                      gGrabIdx  = -1;
std::vector<int>         gGrabPatch;
std::vector<glm::vec2>   gGrabOff;
float                    gGrabZ0   = 0.f;
glm::vec2                gGrabScrOff{0};
glm::vec2                gGrabScr{0};
int                      gGrabT    = 0;
int                      gFreeT    = 0;

// ===================== Утилиты =====================
float smoothstep(float t) {
    t = std::clamp(t, 0.f, 1.f);
    return t * t * (3.f - 2.f * t);
}

glm::vec2 project(const glm::vec3& p, float cx, float cy) {
    float s = FOCAL / (FOCAL - p.z);
    return {(p.x - cx) * s + cx, (p.y - cy) * s + cy};
}

// ===================== Физика =====================

// ===================== Горячие клавиши =====================
const char* keyName(int key) {
    if (key == 0) return "(нет)";
    const char* n = glfwGetKeyName(key, 0);
    if (n) return n;
    switch (key) {
        case GLFW_KEY_SPACE:   return "Space";
        case GLFW_KEY_ESCAPE:  return "Esc";
        case GLFW_KEY_ENTER:   return "Enter";
        case GLFW_KEY_TAB:     return "Tab";
        case GLFW_KEY_BACKSPACE: return "Backspace";
        case GLFW_KEY_INSERT:  return "Insert";
        case GLFW_KEY_DELETE:  return "Delete";
        case GLFW_KEY_RIGHT:   return "Right";
        case GLFW_KEY_LEFT:    return "Left";
        case GLFW_KEY_DOWN:    return "Down";
        case GLFW_KEY_UP:      return "Up";
        case GLFW_KEY_PAGE_UP: return "PageUp";
        case GLFW_KEY_PAGE_DOWN: return "PageDown";
        case GLFW_KEY_HOME:    return "Home";
        case GLFW_KEY_END:     return "End";
        case GLFW_KEY_F1:      return "F1";
        case GLFW_KEY_F2:      return "F2";
        case GLFW_KEY_F3:      return "F3";
        case GLFW_KEY_F4:      return "F4";
        case GLFW_KEY_F5:      return "F5";
        case GLFW_KEY_F6:      return "F6";
        case GLFW_KEY_F7:      return "F7";
        case GLFW_KEY_F8:      return "F8";
        case GLFW_KEY_F9:      return "F9";
        case GLFW_KEY_F10:     return "F10";
        case GLFW_KEY_F11:     return "F11";
        case GLFW_KEY_F12:     return "F12";
        default: return "?";
    }
}

int gWaitingForKey = -1;   // индекс действия, которое ждёт назначения (-1 = нет)
bool gKeyWasDown[ACT_COUNT] = {};

void doFlatten() {
    for (auto& p : gParticles) {
        p.pos = p.rest + glm::vec3(
            gParticles[0].pos.x - gParticles[0].rest.x,
            gParticles[0].pos.y - gParticles[0].rest.y, 0.f);
        p.prev = p.pos;
    }
}

void doCrumple() {
    for (auto& p : gParticles) {
        p.pos.z += (rand() % 100) / 18.f;
        p.prev = p.pos;
    }
}

void doShake() {
    for (auto& p : gParticles) {
        p.pos.z += 25.f + (rand() % 50);
        p.prev.z = p.pos.z - 4.f;
    }
}

void doResetPos(float sw, float sh) {
    float cx = sw * 0.5f, cy = sh * 0.5f;
    for (auto& p : gParticles) {
        p.pos = p.rest + glm::vec3(cx, cy, 0.f);
        p.prev = p.pos;
    }
}

void processHotkeys(float sw, float sh) {
    // захват новой клавиши
    if (gWaitingForKey >= 0) {
        for (int k = GLFW_KEY_SPACE; k <= GLFW_KEY_LAST; ++k) {
            if (glfwGetKey(gWindow, k) == GLFW_PRESS) {
                // проверка, не занята ли уже
                bool used = false;
                for (int i = 0; i < ACT_COUNT; ++i) {
                    if (i != gWaitingForKey && gCfg.hotkeys[i] == k) {
                        used = true;
                        break;
                    }
                }
                if (!used || k == 0) {
                    gCfg.hotkeys[gWaitingForKey] = k;
                }
                gWaitingForKey = -1;
                break;
            }
        }
        // Escape отменяет назначение
        if (glfwGetKey(gWindow, GLFW_KEY_ESCAPE) == GLFW_PRESS) {
            gWaitingForKey = -1;
        }
        return;
    }

    for (int i = 0; i < ACT_COUNT; ++i) {
        int key = gCfg.hotkeys[i];
        if (key == 0) continue;
        bool down = glfwGetKey(gWindow, key) == GLFW_PRESS;
        bool edge = down && !gKeyWasDown[i];
        gKeyWasDown[i] = down;
        if (!edge) continue;

        switch (i) {
            case ACT_TOGGLE_SETTINGS:
                gCfg.showSettings = !gCfg.showSettings;
                break;
            case ACT_FLATTEN:
                doFlatten();
                break;
            case ACT_CRUMPLE:
                doCrumple();
                break;
            case ACT_SHAKE:
                doShake();
                break;
            case ACT_RESET_POS:
                doResetPos(sw, sh);
                break;
            case ACT_PAUSE:
                gCfg.physicsPaused = !gCfg.physicsPaused;
                break;
            case ACT_CYCLE_SHAPE:
                gCfg.shape = (gCfg.shape + 1) % 4;
                break;
        }
    }
}

void buildMesh(float sw, float sh) {
    gParticles.clear();
    gSprings.clear();
    gBendIds.clear();
    gOrigRestLen.clear();

    const float CW = 688.f * gCfg.scaleX;
    const float CH = 504.f * gCfg.scaleY;
    const float cx = sw * 0.5f;
    const float cy = sh * 0.5f;

    for (int j = 0; j < NYC; ++j) {
        for (int i = 0; i < NXC; ++i) {
            Particle p;
            p.rest = {
                (i / float(NXC - 1) - 0.5f) * CW,
                (j / float(NYC - 1) - 0.5f) * CH,
                0.f
            };
            p.pos  = p.rest + glm::vec3(cx, cy, 0.f);
            p.prev = p.pos;
            gParticles.push_back(p);
        }
    }

    auto addSpringGroup = [&](int di, int dj, float k) {
        for (int j = 0; j < NYC; ++j) {
            for (int i = 0; i < NXC; ++i) {
                int ni = i + di;
                int nj = j + dj;
                if (ni < 0 || ni >= NXC || nj < 0 || nj >= NYC) continue;
                int a = j * NXC + i;
                int b = nj * NXC + ni;
                float rest = glm::length(gParticles[b].rest - gParticles[a].rest);
                gSprings.push_back({a, b, rest, k});
                if (std::abs(k - 0.8f) < 0.01f) {
                    gBendIds.push_back((int)gSprings.size() - 1);
                    gOrigRestLen.push_back(rest);
                }
            }
        }
    };

    addSpringGroup(1,  0, 1.0f);
    addSpringGroup(0,  1, 1.0f);
    addSpringGroup(1,  1, 0.6f);
    addSpringGroup(1, -1, 0.6f);
    addSpringGroup(2,  0, 0.8f);
    addSpringGroup(0,  2, 0.8f);
}

void selfCollide() {
    float maxZ = 0.f;
    for (const auto& p : gParticles) maxZ = std::max(maxZ, p.pos.z);
    if (maxZ < 6.f) return;

    const float r2 = 19.f * 19.f;
    for (size_t i = 0; i < gParticles.size(); ++i) {
        int gi = int(i % NXC), gj = int(i / NXC);
        for (size_t j = i + 1; j < gParticles.size(); ++j) {
            int gi2 = int(j % NXC), gj2 = int(j / NXC);
            if (std::max(std::abs(gi - gi2), std::abs(gj - gj2)) < 4) continue;

            glm::vec2 dxy = glm::vec2(gParticles[i].pos) - glm::vec2(gParticles[j].pos);
            if (glm::dot(dxy, dxy) >= r2) continue;

            float dz = gParticles[i].pos.z - gParticles[j].pos.z;
            if (dz > 0.f && dz < THICKNESS) {
                float gap = THICKNESS - dz;
                float upW   = (gParticles[j].pos.z <= 0.5f) ? 1.f : 0.5f;
                float downW = (gParticles[i].pos.z <= 0.5f) ? 0.f : 0.5f;
                gParticles[i].pos.z += gap * upW * 0.5f;
                gParticles[j].pos.z -= gap * downW * 0.5f;
            }
        }
    }
}

void settleFolds() {
    for (size_t k = 0; k < gBendIds.size(); ++k) {
        Spring& s = gSprings[gBendIds[k]];
        Particle& A = gParticles[s.a];
        Particle& B = gParticles[s.b];
        float d = glm::length(B.pos - A.pos);
        bool low = A.pos.z < THICKNESS + 1.f && B.pos.z < THICKNESS + 1.f;
        if (low) {
            float orig = gOrigRestLen[k];
            s.rest = std::clamp(s.rest + (d - s.rest) * gCfg.foldMemory, orig * 0.25f, orig);
        }
    }
}

void updatePhysics(float cx, float cy, const glm::vec2& cur, bool pressed) {
    if (pressed && !gGrabbing) {
        float best = 1e9f;
        int bestI = -1;
        for (size_t i = 0; i < gParticles.size(); ++i) {
            glm::vec2 scr = project(gParticles[i].pos, cx, cy);
            float d = glm::length(scr - cur);
            float score = d - 0.4f * gParticles[i].pos.z;
            if (d < 40.f && score < best) {
                best = score;
                bestI = (int)i;
            }
        }
        if (bestI >= 0) {
            gGrabbing = true;
            gGrabIdx = bestI;
            gGrabPatch.clear();
            gGrabOff.clear();
            glm::vec2 base = glm::vec2(gParticles[bestI].rest);
            for (size_t i = 0; i < gParticles.size(); ++i) {
                if (glm::length(glm::vec2(gParticles[i].rest) - base) < 32.f) {
                    gGrabPatch.push_back((int)i);
                    gGrabOff.push_back(glm::vec2(gParticles[i].pos) - glm::vec2(gParticles[bestI].pos));
                }
            }
            gGrabZ0 = gParticles[bestI].pos.z;
            glm::vec2 scr = project(gParticles[bestI].pos, cx, cy);
            gGrabScrOff = scr - cur;
            gGrabScr = scr;
            gGrabT = 0;
        }
    }

    if (!pressed) {
        gGrabbing = false;
        gGrabIdx = -1;
        ++gFreeT;
    } else {
        gFreeT = 0;
    }

    if (gCfg.physicsPaused) {
        // только пин при паузе
        if (gGrabbing) {
            ++gGrabT;
            glm::vec2 want = cur + gGrabScrOff;
            gGrabScr += glm::clamp((want - gGrabScr) * 0.6f, glm::vec2(-50.f), glm::vec2(50.f));
            float z = gGrabZ0 + gCfg.liftHeight * smoothstep(gGrabT / 14.f);
            float s = FOCAL / (FOCAL - z);
            float wx = cx + (gGrabScr.x - cx) / s;
            float wy = cy + (gGrabScr.y - cy) / s;
            for (size_t k = 0; k < gGrabPatch.size(); ++k) {
                int idx = gGrabPatch[k];
                gParticles[idx].pos = {wx + gGrabOff[k].x, wy + gGrabOff[k].y, z};
                gParticles[idx].prev = gParticles[idx].pos;
            }
        }
        return;
    }

    // Verlet
    for (auto& p : gParticles) {
        glm::vec3 V = p.pos - p.prev;
        if (p.pos.z < THICKNESS + 1.f) {
            V.x *= gCfg.friction;
            V.y *= gCfg.friction;
        }
        V *= 0.99f;
        p.prev = p.pos;
        p.pos += V;
        p.pos.z -= gCfg.gravity;
        p.pos.z = std::max(p.pos.z, 0.f);
    }

    // Pin
    if (gGrabbing) {
        ++gGrabT;
        glm::vec2 want = cur + gGrabScrOff;
        gGrabScr += glm::clamp((want - gGrabScr) * 0.6f, glm::vec2(-50.f), glm::vec2(50.f));
        float z = gGrabZ0 + gCfg.liftHeight * smoothstep(gGrabT / 14.f);
        float s = FOCAL / (FOCAL - z);
        float wx = cx + (gGrabScr.x - cx) / s;
        float wy = cy + (gGrabScr.y - cy) / s;
        for (size_t k = 0; k < gGrabPatch.size(); ++k) {
            int idx = gGrabPatch[k];
            gParticles[idx].pos = {wx + gGrabOff[k].x, wy + gGrabOff[k].y, z};
            gParticles[idx].prev = gParticles[idx].pos;
        }
    }

    for (int it = 0; it < ITERATIONS; ++it) {
        if (gGrabbing) {
            float z = gGrabZ0 + gCfg.liftHeight * smoothstep(gGrabT / 14.f);
            float s = FOCAL / (FOCAL - z);
            float wx = cx + (gGrabScr.x - cx) / s;
            float wy = cy + (gGrabScr.y - cy) / s;
            for (size_t k = 0; k < gGrabPatch.size(); ++k) {
                int idx = gGrabPatch[k];
                gParticles[idx].pos = {wx + gGrabOff[k].x, wy + gGrabOff[k].y, z};
            }
        }
        for (auto& s : gSprings) {
            Particle& A = gParticles[s.a];
            Particle& B = gParticles[s.b];
            glm::vec3 d = B.pos - A.pos;
            float dist = glm::length(d) + 1e-9f;
            glm::vec3 corr = d * ((dist - s.rest) / dist) * (0.5f * s.k * gCfg.stiffness);
            A.pos += corr;
            B.pos -= corr;
        }
        for (auto& p : gParticles) p.pos.z = std::max(p.pos.z, 0.f);
    }

    selfCollide();
    for (auto& p : gParticles) p.pos.z = std::max(p.pos.z, 0.f);

    if (!gGrabbing && gFreeT > 25) settleFolds();
}

// ===================== Рендер-меш =====================
void fineMesh(std::vector<glm::vec3>& out) {
    out.resize(NYR * NXR);
    for (int j = 0; j < NYR; ++j) {
        float v = j / float(NYR - 1) * (NYC - 1);
        int j0 = std::min((int)std::floor(v), NYC - 2);
        float fj = v - j0;
        for (int i = 0; i < NXR; ++i) {
            float u = i / float(NXR - 1) * (NXC - 1);
            int i0 = std::min((int)std::floor(u), NXC - 2);
            float fi = u - i0;
            auto sample = [&](int ii, int jj) {
                return gParticles[jj * NXC + ii].pos;
            };
            out[j * NXR + i] =
                (1.f - fi) * (1.f - fj) * sample(i0, j0) +
                fi * (1.f - fj) * sample(i0 + 1, j0) +
                (1.f - fi) * fj * sample(i0, j0 + 1) +
                fi * fj * sample(i0 + 1, j0 + 1);
        }
    }
}

// ===================== Шейдеры =====================
const char* VS = R"(
#version 330 core
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aUV;
layout(location = 2) in vec3 aNrm;
uniform mat4 uMVP;
out vec2 vUV;
out vec3 vNrm;
out vec3 vPos;
void main() {
    vUV  = aUV;
    vNrm = aNrm;
    vPos = aPos;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
)";

const char* FS = R"(
#version 330 core
in vec2 vUV;
in vec3 vNrm;
in vec3 vPos;
uniform sampler2D uTex;
uniform vec3 uLightDir;
uniform vec3 uColorFilter;
uniform float uPile;
uniform float uFringe;
uniform int uShape;
uniform float uTime;
out vec4 FragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float shapeMask(vec2 uv) {
    vec2 c = uv * 2.0 - 1.0;
    if (uShape == 0) return 1.0;
    if (uShape == 1) return 1.0 - smoothstep(0.88, 1.02, length(c * vec2(1.0, 1.22)));
    if (uShape == 2) return 1.0 - smoothstep(0.88, 1.02, length(c));
    float w = 0.11 * sin(c.x * 6.5 + uTime * 0.3) + 0.07 * sin(c.y * 5.0);
    return 1.0 - smoothstep(0.80 + w, 0.96 + w, length(c * vec2(1.0, 1.12)));
}

void main() {
    float mask = shapeMask(vUV);
    if (mask < 0.02) discard;

    vec3 n = normalize(vNrm);
    float facing = n.z >= -0.05 ? 1.0 : -1.0;
    n *= facing;

    // мягкий AO по наклону
    float ao = mix(0.55, 1.0, clamp(abs(n.z), 0.0, 1.0));
    ao = pow(ao, 1.2);

    vec3 L = normalize(uLightDir);
    float ndl = max(dot(n, L), 0.0);
    // half-lambert для ткани
    float wrap = ndl * 0.5 + 0.5;
    float sheen = 0.18 * pow(ndl, 6.0);
    float shade = (0.38 + 0.50 * wrap + sheen) * ao;

    vec3 tex = texture(uTex, vUV).rgb * uColorFilter;

    // изнанка
    if (facing < 0.0) {
        float g = dot(tex, vec3(0.299, 0.587, 0.114));
        tex = mix(vec3(g) * 0.55, vec3(0.62, 0.58, 0.68), 0.45);
        shade *= 0.85;
    }

    // процедурный ворс / переплетение
    float weave = abs(sin(vUV.x * 220.0)) * abs(sin(vUV.y * 180.0));
    float pile = hash(floor(vUV * 280.0));
    tex += (pile - 0.5) * uPile * 0.09;
    tex *= 0.92 + 0.08 * weave;

    // бахрома по краю
    float edge = min(min(vUV.x, 1.0 - vUV.x), min(vUV.y, 1.0 - vUV.y));
    if (edge < uFringe) {
        float f = edge / max(uFringe, 1e-4);
        float fringeNoise = hash(vUV * 90.0);
        if (f < 0.35 && fringeNoise > 0.45 + f) discard;
        tex *= 0.55 + 0.45 * f;
        shade *= 0.7 + 0.3 * f;
    }

    // мягкий край маски
    float alpha = smoothstep(0.02, 0.12, mask);
    FragColor = vec4(tex * shade, alpha);
}
)";

GLuint compileShader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = 0;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[512];
        glGetShaderInfoLog(s, 512, nullptr, log);
        std::cerr << "Shader compile error:\n" << log << std::endl;
    }
    return s;
}

void initGL() {
    GLuint vs = compileShader(GL_VERTEX_SHADER, VS);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, FS);
    gProgram = glCreateProgram();
    glAttachShader(gProgram, vs);
    glAttachShader(gProgram, fs);
    glLinkProgram(gProgram);
    glDeleteShader(vs);
    glDeleteShader(fs);

    glGenVertexArrays(1, &gVao);
    glGenBuffers(1, &gVbo);
    glGenBuffers(1, &gEbo);

    gIndices.clear();
    for (int j = 0; j < NYR - 1; ++j) {
        for (int i = 0; i < NXR - 1; ++i) {
            unsigned a = j * NXR + i;
            unsigned b = a + 1;
            unsigned c = a + NXR;
            unsigned d = c + 1;
            gIndices.push_back(a); gIndices.push_back(b); gIndices.push_back(d);
            gIndices.push_back(a); gIndices.push_back(d); gIndices.push_back(c);
        }
    }
    gIndexCount = (int)gIndices.size();

    glBindVertexArray(gVao);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, gEbo);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, gIndices.size() * sizeof(unsigned), gIndices.data(), GL_STATIC_DRAW);
    glBindVertexArray(0);

    // Процедурная текстура 64x64 — персидский орнамент (упрощённо)
    const int TW = 64, TH = 64;
    std::vector<unsigned char> px(TW * TH * 4);
    for (int y = 0; y < TH; ++y) {
        for (int x = 0; x < TW; ++x) {
            float u = x / float(TW);
            float v = y / float(TH);
            // базовый бордовый
            float r = 0.55f + 0.15f * sin(u * 18.0f) * sin(v * 14.0f);
            float g = 0.12f + 0.08f * sin(u * 22.0f + 1.0f);
            float b = 0.14f + 0.10f * cos(v * 16.0f);
            // медальон в центре
            float d = hypotf(u - 0.5f, v - 0.5f);
            if (d < 0.22f) {
                r = 0.75f; g = 0.55f; b = 0.20f;
            } else if (d < 0.28f) {
                r = 0.20f; g = 0.15f; b = 0.35f;
            }
            // рамка
            float border = std::min({u, v, 1.f - u, 1.f - v});
            if (border < 0.06f) {
                r = 0.15f; g = 0.10f; b = 0.25f;
            }
            int i = (y * TW + x) * 4;
            px[i+0] = (unsigned char)(std::clamp(r, 0.f, 1.f) * 255);
            px[i+1] = (unsigned char)(std::clamp(g, 0.f, 1.f) * 255);
            px[i+2] = (unsigned char)(std::clamp(b, 0.f, 1.f) * 255);
            px[i+3] = 255;
        }
    }
    glGenTextures(1, &gTexId);
    glBindTexture(GL_TEXTURE_2D, gTexId);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, TW, TH, 0, GL_RGBA, GL_UNSIGNED_BYTE, px.data());
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
    glGenerateMipmap(GL_TEXTURE_2D);
}

void loadTexture(const char* path) {
    int w, h, n;
    unsigned char* data = stbi_load(path, &w, &h, &n, 4);
    if (!data) {
        std::cerr << "Failed to load texture: " << path << std::endl;
        return;
    }
    glBindTexture(GL_TEXTURE_2D, gTexId);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
    glGenerateMipmap(GL_TEXTURE_2D);
    stbi_image_free(data);
    snprintf(gCfg.texturePath, sizeof(gCfg.texturePath), "%s", path);
}

void updateRenderMesh() {
    std::vector<glm::vec3> fine;
    fineMesh(fine);

    gVertices.clear();
    gVertices.reserve(NYR * NXR * 8);

    for (int j = 0; j < NYR; ++j) {
        for (int i = 0; i < NXR; ++i) {
            glm::vec3 p = fine[j * NXR + i];
            glm::vec3 n(0.f, 0.f, 1.f);
            if (i < NXR - 1 && j < NYR - 1) {
                glm::vec3 d1 = fine[j * NXR + i + 1] - p;
                glm::vec3 d2 = fine[(j + 1) * NXR + i] - p;
                n = glm::normalize(glm::cross(d1, d2));
            }
            float u = i / float(NXR - 1);
            float v = j / float(NYR - 1);
            gVertices.push_back(p.x);
            gVertices.push_back(p.y);
            gVertices.push_back(p.z);
            gVertices.push_back(u);
            gVertices.push_back(v);
            gVertices.push_back(n.x);
            gVertices.push_back(n.y);
            gVertices.push_back(n.z);
        }
    }

    glBindVertexArray(gVao);
    glBindBuffer(GL_ARRAY_BUFFER, gVbo);
    glBufferData(GL_ARRAY_BUFFER, gVertices.size() * sizeof(float), gVertices.data(), GL_DYNAMIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, 8 * sizeof(float), (void*)0);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 8 * sizeof(float), (void*)(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 3, GL_FLOAT, GL_FALSE, 8 * sizeof(float), (void*)(5 * sizeof(float)));
    glBindVertexArray(0);
}

// ===================== WinAPI / трей =====================
HICON loadAppIcon() {
    // ищем icon.ico рядом с exe
    wchar_t path[MAX_PATH];
    GetModuleFileNameW(nullptr, path, MAX_PATH);
    // обрезаем до папки
    wchar_t* slash = wcsrchr(path, L'\\');
    if (slash) {
        wcscpy_s(slash + 1, MAX_PATH - (slash - path + 1), L"icon.ico");
        HICON h = (HICON)LoadImageW(nullptr, path, IMAGE_ICON, 0, 0, LR_LOADFROMFILE | LR_DEFAULTSIZE);
        if (h) return h;
    }
    return LoadIcon(nullptr, IDI_APPLICATION);
}

void createTrayIcon() {
    ZeroMemory(&gNid, sizeof(gNid));
    gNid.cbSize = sizeof(gNid);
    gNid.hWnd = gHwnd;
    gNid.uID = 1;
    gNid.uFlags = NIF_ICON | NIF_MESSAGE | NIF_TIP;
    gNid.uCallbackMessage = WM_APP + 1;
    gNid.hIcon = loadAppIcon();
    wcscpy_s(gNid.szTip, L"RugSim");
    Shell_NotifyIconW(NIM_ADD, &gNid);

    // иконка окна
    HICON hWin = loadAppIcon();
    SendMessage(gHwnd, WM_SETICON, ICON_BIG, (LPARAM)hWin);
    SendMessage(gHwnd, WM_SETICON, ICON_SMALL, (LPARAM)hWin);
}

void removeTrayIcon() {
    Shell_NotifyIconW(NIM_DELETE, &gNid);
}

void applyPlacement() {
    LONG_PTR ex = GetWindowLongPtr(gHwnd, GWL_EXSTYLE);
    // LAYERED + TOPMOST. Не ставим TRANSPARENT, чтобы клики по ковру работали.
    ex |= WS_EX_LAYERED | WS_EX_TOPMOST;
    // Убираем appwindow, чтобы меньше мешало в alt-tab (опционально)
    SetWindowLongPtr(gHwnd, GWL_EXSTYLE, ex);

    // Используем per-pixel alpha через DWM / transparent framebuffer.
    // Color-key больше не нужен — clear color = (0,0,0,0).
    // На всякий случай оставляем полный альфа-блендинг окна.
    SetLayeredWindowAttributes(gHwnd, 0, 255, LWA_ALPHA);

    SetWindowPos(gHwnd, HWND_TOPMOST, 0, 0, 0, 0,
                 SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE);

    // Просим DWM не рисовать фон окна
    BOOL value = TRUE;
    DwmSetWindowAttribute(gHwnd, 20 /* DWMWA_NCRENDERING_POLICY alternative */, &value, sizeof(value));
}

void setAutostart(bool enable) {
    HKEY hKey = nullptr;
    if (RegOpenKeyExW(HKEY_CURRENT_USER,
                      L"Software\\Microsoft\\Windows\\CurrentVersion\\Run",
                      0, KEY_WRITE, &hKey) == ERROR_SUCCESS) {
        if (enable) {
            wchar_t path[MAX_PATH];
            GetModuleFileNameW(nullptr, path, MAX_PATH);
            RegSetValueExW(hKey, L"RugSim", 0, REG_SZ,
                           (const BYTE*)path,
                           (DWORD)((wcslen(path) + 1) * sizeof(wchar_t)));
        } else {
            RegDeleteValueW(hKey, L"RugSim");
        }
        RegCloseKey(hKey);
    }
}

// ===================== Сохранение =====================
void saveState(const char* path) {
    std::ofstream f(path, std::ios::binary);
    if (!f) return;
    f.write(reinterpret_cast<const char*>(&gCfg), sizeof(gCfg));
    size_t n = gParticles.size();
    f.write(reinterpret_cast<const char*>(&n), sizeof(n));
    for (const auto& p : gParticles) {
        f.write(reinterpret_cast<const char*>(&p.pos), sizeof(p.pos));
        f.write(reinterpret_cast<const char*>(&p.prev), sizeof(p.prev));
    }
}

void loadState(const char* path) {
    std::ifstream f(path, std::ios::binary);
    if (!f) return;
    f.read(reinterpret_cast<char*>(&gCfg), sizeof(gCfg));
    size_t n = 0;
    f.read(reinterpret_cast<char*>(&n), sizeof(n));
    if (n == gParticles.size()) {
        for (auto& p : gParticles) {
            f.read(reinterpret_cast<char*>(&p.pos), sizeof(p.pos));
            f.read(reinterpret_cast<char*>(&p.prev), sizeof(p.prev));
        }
    }
}

// ===================== UI =====================
void drawUI() {
    if (!gCfg.showSettings) return;

    ImGui::SetNextWindowSize(ImVec2(400, 560), ImGuiCond_FirstUseEver);
    ImGui::SetNextWindowPos(ImVec2(40, 40), ImGuiCond_FirstUseEver);
    ImGui::Begin("Настройки ковра", &gCfg.showSettings, ImGuiWindowFlags_NoCollapse);

    if (ImGui::CollapsingHeader("Расположение", ImGuiTreeNodeFlags_DefaultOpen)) {
        ImGui::Combo("Режим", &gCfg.placement,
                     "Рабочий стол\0Браузер\0Привязка к окну\0Поверх всех\0Панель задач\0");
        if (ImGui::Button("Применить", ImVec2(-1, 0))) applyPlacement();
    }

    if (ImGui::CollapsingHeader("Внешний вид", ImGuiTreeNodeFlags_DefaultOpen)) {
        ImGui::Combo("Форма", &gCfg.shape, "Прямоугольник\0Овал\0Круг\0Фигурный\0");
        ImGui::Combo("Стиль", &gCfg.preset, "Персидский\0Скандинавский\0Мех\0Газон\0");
        if (ImGui::Button("Своя текстура...", ImVec2(-1, 0))) {
            OPENFILENAMEA ofn{};
            char file[260]{};
            ofn.lStructSize = sizeof(ofn);
            ofn.hwndOwner = gHwnd;
            ofn.lpstrFilter = "Images\0*.png;*.jpg;*.jpeg;*.bmp\0All\0*.*\0";
            ofn.lpstrFile = file;
            ofn.nMaxFile = 260;
            ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST;
            if (GetOpenFileNameA(&ofn)) loadTexture(file);
        }
        ImGui::SliderFloat("Ширина", &gCfg.scaleX, 0.3f, 2.5f, "%.2f");
        ImGui::SliderFloat("Длина", &gCfg.scaleY, 0.3f, 2.5f, "%.2f");
        ImGui::ColorEdit3("Цвет", &gCfg.colorFilter.x);
        ImGui::SliderFloat("Ворс", &gCfg.pileDensity, 0.f, 1.f, "%.2f");
        ImGui::SliderFloat("Бахрома", &gCfg.fringeLen, 0.f, 0.4f, "%.2f");
    }

    if (ImGui::CollapsingHeader("Физика", ImGuiTreeNodeFlags_DefaultOpen)) {
        ImGui::SliderFloat("Гравитация", &gCfg.gravity, 0.05f, 1.0f, "%.2f");
        ImGui::SliderFloat("Жёсткость", &gCfg.stiffness, 0.2f, 2.0f, "%.2f");
        ImGui::SliderFloat("Трение", &gCfg.friction, 0.4f, 0.95f, "%.2f");
        ImGui::SliderFloat("Подъём", &gCfg.liftHeight, 20.f, 150.f, "%.0f");
        ImGui::SliderFloat("Складки", &gCfg.foldMemory, 0.05f, 0.5f, "%.2f");
        if (ImGui::Button("Расправить")) doFlatten();
        ImGui::SameLine();
        if (ImGui::Button("Скомкать")) doCrumple();
        ImGui::SameLine();
        if (ImGui::Button("Встряхнуть")) doShake();
    }

    if (ImGui::CollapsingHeader("Клавиши")) {
        ImGui::TextDisabled("Кнопка → новая клавиша. Esc — отмена. X — выкл.");
        for (int i = 0; i < ACT_COUNT; ++i) {
            ImGui::PushID(i);
            if (gWaitingForKey == i) {
                ImGui::Button("нажмите клавишу...", ImVec2(100, 0));
            } else {
                char label[32];
                snprintf(label, sizeof(label), "%s", keyName(gCfg.hotkeys[i]));
                if (ImGui::Button(label, ImVec2(100, 0))) gWaitingForKey = i;
            }
            ImGui::SameLine();
            ImGui::Text("%s", HotActionNames[i]);
            ImGui::SameLine(ImGui::GetWindowWidth() - 50);
            if (ImGui::SmallButton("X")) gCfg.hotkeys[i] = 0;
            ImGui::PopID();
        }
        if (ImGui::Button("По умолчанию", ImVec2(-1, 0))) {
            gCfg.hotkeys[ACT_TOGGLE_SETTINGS] = GLFW_KEY_F1;
            gCfg.hotkeys[ACT_FLATTEN]         = GLFW_KEY_R;
            gCfg.hotkeys[ACT_CRUMPLE]         = GLFW_KEY_C;
            gCfg.hotkeys[ACT_SHAKE]           = GLFW_KEY_V;
            gCfg.hotkeys[ACT_RESET_POS]       = GLFW_KEY_HOME;
            gCfg.hotkeys[ACT_PAUSE]           = GLFW_KEY_SPACE;
            gCfg.hotkeys[ACT_CYCLE_SHAPE]     = GLFW_KEY_TAB;
        }
    }

    if (ImGui::CollapsingHeader("Система")) {
        if (ImGui::Button("Сохранить", ImVec2(-1, 0))) saveState("rug_state.bin");
        if (ImGui::Button("Автозагрузка: вкл")) setAutostart(true);
        ImGui::SameLine();
        if (ImGui::Button("Автозагрузка: выкл")) setAutostart(false);
    }

    ImGui::End();
}

// ===================== Main =====================
int main() {
    if (!glfwInit()) {
        std::cerr << "Failed to init GLFW\n";
        return 1;
    }

    glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
    glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
    glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
    glfwWindowHint(GLFW_DECORATED, GLFW_FALSE);
    glfwWindowHint(GLFW_TRANSPARENT_FRAMEBUFFER, GLFW_TRUE);
    glfwWindowHint(GLFW_FLOATING, GLFW_TRUE);
    glfwWindowHint(GLFW_RESIZABLE, GLFW_FALSE);
    glfwWindowHint(GLFW_FOCUS_ON_SHOW, GLFW_FALSE);
    glfwWindowHint(GLFW_MOUSE_PASSTHROUGH, GLFW_FALSE);

    GLFWmonitor* mon = glfwGetPrimaryMonitor();
    const GLFWvidmode* mode = glfwGetVideoMode(mon);
    int sw = mode->width;
    int sh = mode->height;

    gWindow = glfwCreateWindow(sw, sh, "RugSim", nullptr, nullptr);
    if (!gWindow) {
        std::cerr << "Failed to create window\n";
        glfwTerminate();
        return 1;
    }

    glfwMakeContextCurrent(gWindow);
    glfwSwapInterval(1);

    if (!gladLoadGLLoader((GLADloadproc)glfwGetProcAddress)) {
        std::cerr << "Failed to load GLAD\n";
        return 1;
    }

    gHwnd = glfwGetWin32Window(gWindow);
    applyPlacement();
    createTrayIcon();

    IMGUI_CHECKVERSION();
    ImGui::CreateContext();
    ImGuiIO& io = ImGui::GetIO();
    io.ConfigFlags |= ImGuiConfigFlags_NavEnableKeyboard;

    // Кириллица: загружаем системный шрифт Windows
    ImFontConfig fontCfg;
    fontCfg.OversampleH = 2;
    fontCfg.OversampleV = 2;
    fontCfg.PixelSnapH = true;
    const char* fontPaths[] = {
        "C:\\Windows\\Fonts\\segoeui.ttf",
        "C:\\Windows\\Fonts\\arial.ttf",
        "C:\\Windows\\Fonts\\tahoma.ttf",
        "C:\\Windows\\Fonts\\calibri.ttf"
    };
    ImFont* font = nullptr;
    for (const char* fp : fontPaths) {
        if (GetFileAttributesA(fp) != INVALID_FILE_ATTRIBUTES) {
            font = io.Fonts->AddFontFromFileTTF(fp, 16.0f, &fontCfg,
                io.Fonts->GetGlyphRangesCyrillic());
            if (font) break;
        }
    }
    if (!font) {
        io.Fonts->AddFontDefault();
    }

    // Приятный тёмный стиль
    ImGui::StyleColorsDark();
    ImGuiStyle& style = ImGui::GetStyle();
    style.WindowRounding    = 10.f;
    style.ChildRounding     = 8.f;
    style.FrameRounding     = 6.f;
    style.PopupRounding     = 6.f;
    style.GrabRounding      = 4.f;
    style.TabRounding       = 6.f;
    style.WindowBorderSize  = 0.f;
    style.FrameBorderSize   = 0.f;
    style.WindowPadding     = ImVec2(14, 12);
    style.FramePadding      = ImVec2(10, 6);
    style.ItemSpacing       = ImVec2(10, 8);
    style.ItemInnerSpacing  = ImVec2(8, 5);
    style.ScrollbarSize     = 12.f;
    style.GrabMinSize       = 10.f;

    ImVec4* c = style.Colors;
    c[ImGuiCol_WindowBg]        = ImVec4(0.09f, 0.09f, 0.11f, 0.96f);
    c[ImGuiCol_ChildBg]         = ImVec4(0.11f, 0.11f, 0.14f, 1.00f);
    c[ImGuiCol_PopupBg]         = ImVec4(0.10f, 0.10f, 0.13f, 0.98f);
    c[ImGuiCol_Border]          = ImVec4(0.25f, 0.25f, 0.30f, 0.50f);
    c[ImGuiCol_FrameBg]         = ImVec4(0.16f, 0.16f, 0.20f, 1.00f);
    c[ImGuiCol_FrameBgHovered]  = ImVec4(0.22f, 0.22f, 0.28f, 1.00f);
    c[ImGuiCol_FrameBgActive]   = ImVec4(0.28f, 0.22f, 0.30f, 1.00f);
    c[ImGuiCol_TitleBg]         = ImVec4(0.12f, 0.10f, 0.14f, 1.00f);
    c[ImGuiCol_TitleBgActive]   = ImVec4(0.18f, 0.12f, 0.18f, 1.00f);
    c[ImGuiCol_Header]          = ImVec4(0.28f, 0.16f, 0.22f, 1.00f);
    c[ImGuiCol_HeaderHovered]   = ImVec4(0.36f, 0.20f, 0.28f, 1.00f);
    c[ImGuiCol_HeaderActive]    = ImVec4(0.42f, 0.24f, 0.32f, 1.00f);
    c[ImGuiCol_Button]          = ImVec4(0.32f, 0.16f, 0.22f, 1.00f);
    c[ImGuiCol_ButtonHovered]   = ImVec4(0.42f, 0.22f, 0.28f, 1.00f);
    c[ImGuiCol_ButtonActive]    = ImVec4(0.50f, 0.26f, 0.32f, 1.00f);
    c[ImGuiCol_CheckMark]       = ImVec4(0.90f, 0.45f, 0.50f, 1.00f);
    c[ImGuiCol_SliderGrab]      = ImVec4(0.70f, 0.30f, 0.38f, 1.00f);
    c[ImGuiCol_SliderGrabActive]= ImVec4(0.85f, 0.40f, 0.48f, 1.00f);
    c[ImGuiCol_Separator]       = ImVec4(0.30f, 0.22f, 0.28f, 0.70f);
    c[ImGuiCol_Text]            = ImVec4(0.92f, 0.90f, 0.92f, 1.00f);
    c[ImGuiCol_TextDisabled]    = ImVec4(0.50f, 0.48f, 0.52f, 1.00f);

    ImGui_ImplGlfw_InitForOpenGL(gWindow, true);
    ImGui_ImplOpenGL3_Init("#version 330");

    initGL();
    buildMesh(static_cast<float>(sw), static_cast<float>(sh));
    loadState("rug_state.bin");

    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    glDisable(GL_DEPTH_TEST);
    // Полностью прозрачный фон (не цветовой ключ)
    glClearColor(0.f, 0.f, 0.f, 0.f);

    while (!glfwWindowShouldClose(gWindow) && gRunning) {
        glfwPollEvents();

        if (glfwGetKey(gWindow, GLFW_KEY_ESCAPE) == GLFW_PRESS && gWaitingForKey < 0)
            gRunning = false;

        processHotkeys(static_cast<float>(sw), static_cast<float>(sh));

        double mx, my;
        glfwGetCursorPos(gWindow, &mx, &my);
        bool pressed = glfwGetMouseButton(gWindow, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS;

        float cx = sw * 0.5f;
        float cy = sh * 0.5f;
        updatePhysics(cx, cy, {static_cast<float>(mx), static_cast<float>(my)}, pressed);
        updateRenderMesh();

        glViewport(0, 0, sw, sh);
        glClear(GL_COLOR_BUFFER_BIT);

        glUseProgram(gProgram);
        glm::mat4 proj = glm::ortho(0.f, static_cast<float>(sw),
                                    static_cast<float>(sh), 0.f, -3000.f, 3000.f);
        glUniformMatrix4fv(glGetUniformLocation(gProgram, "uMVP"), 1, GL_FALSE, glm::value_ptr(proj));
        glUniform3f(glGetUniformLocation(gProgram, "uLightDir"), -0.35f, -0.45f, 0.82f);
        glUniform3fv(glGetUniformLocation(gProgram, "uColorFilter"), 1, &gCfg.colorFilter.x);
        glUniform1f(glGetUniformLocation(gProgram, "uPile"), gCfg.pileDensity);
        glUniform1f(glGetUniformLocation(gProgram, "uFringe"), gCfg.fringeLen);
        glUniform1i(glGetUniformLocation(gProgram, "uShape"), gCfg.shape);
        glUniform1f(glGetUniformLocation(gProgram, "uTime"), static_cast<float>(glfwGetTime()));

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, gTexId);
        glUniform1i(glGetUniformLocation(gProgram, "uTex"), 0);

        glBindVertexArray(gVao);
        glDrawElements(GL_TRIANGLES, gIndexCount, GL_UNSIGNED_INT, nullptr);
        glBindVertexArray(0);

        // ImGui
        ImGui_ImplOpenGL3_NewFrame();
        ImGui_ImplGlfw_NewFrame();
        ImGui::NewFrame();
        drawUI();
        ImGui::Render();
        ImGui_ImplOpenGL3_RenderDrawData(ImGui::GetDrawData());

        glfwSwapBuffers(gWindow);
    }

    saveState("rug_state.bin");
    removeTrayIcon();

    ImGui_ImplOpenGL3_Shutdown();
    ImGui_ImplGlfw_Shutdown();
    ImGui::DestroyContext();

    glfwDestroyWindow(gWindow);
    glfwTerminate();
    return 0;
}