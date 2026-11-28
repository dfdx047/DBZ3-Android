// Opções gráficas dos Budokai no Renut: ver renut_effects.h.

#include "renut_effects.h"

#include <rex/cvar.h>
#include <rex/logging.h>

#include <vector>

namespace swordman::renut_effects {
namespace {
constexpr uint64_t kFxaa = 0xF5F4D761A981B87Dull, kDof = 0x4DFCBC49057E5721ull;
constexpr uint64_t kBloomChain = 0x555EBAAEF8F61839ull, kBloomSource = 0xCB0605B416DF85B8ull,
                   kCopy = 0x6E57A6E305D5D69Bull;

struct FrameResolve {
  const void* surface;
  uint32_t width;
  uint32_t dest;
  bool clears;
  bool dropped;
};
std::vector<FrameResolve> g_frame;
uint64_t g_frame_of = UINT64_MAX;
struct Learned {
  uint32_t dest;
  int kind;  // 0 FXAA, 1 profundidade de campo
  uint64_t seen;
};
std::vector<Learned> g_learned;
uint32_t g_logs = 0;

// As opções (dbz3_fx_*, definidas no SDK, vulkan/command_processor.cpp, noutra biblioteca): lidas pelo nome uma vez
// por frame (mudam ao vivo no menu do jogo).
bool g_fxaa_off = false, g_dof_off = false, g_bloom_off = false;

void Sync(uint64_t frame) {
  if (g_frame_of != frame) {
    g_frame_of = frame;
    g_frame.clear();
    g_fxaa_off = rex::cvar::GetFlagByName("dbz3_fx_fxaa") == "false";
    g_dof_off = rex::cvar::GetFlagByName("dbz3_fx_dof") == "false";
    g_bloom_off = rex::cvar::GetFlagByName("dbz3_fx_bloom") == "false";
  }
}

bool KindOff(int kind) { return kind == 0 ? g_fxaa_off : g_dof_off; }

const FrameResolve* LastResolveTo(uint32_t dest) {
  for (auto it = g_frame.rbegin(); it != g_frame.rend(); ++it)
    if (it->dest == dest) return &*it;
  return nullptr;
}
}  // namespace

bool BudokaiResolveDropsClear(uint64_t frame, const void* surface, uint32_t surface_width, uint32_t dest_va,
                              bool clears) {
  Sync(frame);
  bool drop = false;
  if (clears) {
    for (const Learned& l : g_learned)
      if (l.dest == dest_va && KindOff(l.kind) && frame <= l.seen + 2) {
        drop = true;
        break;
      }
  }
  if (g_frame.size() < 64) g_frame.push_back({surface, surface_width, dest_va, clears, drop});
  return drop;
}

bool BudokaiSkipDraw(uint64_t frame, uint64_t ucode_hash, bool opaque, const void* target, uint32_t target_width,
                     const uint32_t* textures, uint32_t count) {
  Sync(frame);
  if (g_bloom_off) {
    if (ucode_hash == kBloomChain) return true;
    if (ucode_hash == kBloomSource && target_width == 320) return true;
    if (ucode_hash == kCopy && !opaque && count) {
      const FrameResolve* r = LastResolveTo(textures[0]);
      if (r && r->width <= 160) return true;
    }
  }
  const int kind = ucode_hash == kFxaa ? 0 : ucode_hash == kDof ? 1 : -1;
  if (kind < 0 || !opaque || !KindOff(kind)) return false;
  // A textura do efeito que é uma cópia, deste frame, do alvo em que ele desenha (a profundidade de campo também lê
  // o desfoque pequeno).
  uint32_t src = 0;
  const FrameResolve* r = nullptr;
  bool same_target = false;
  for (uint32_t i = 0; i < count && !same_target; ++i) {
    const FrameResolve* found = LastResolveTo(textures[i]);
    const bool same = found && found->surface == target;
    if (!r || same) {
      src = textures[i];
      r = found;
      same_target = same;
    }
  }
  if (!src) return false;
  Learned* learned = nullptr;
  for (Learned& l : g_learned)
    if (l.dest == src && l.kind == kind) learned = &l;
  if (learned) learned->seen = frame;
  if (same_target && (!r->clears || r->dropped)) return true;
  if (same_target && r->clears && !learned) {
    // Este frame já perdeu o ecrã na limpeza: desenha-se; dos próximos em diante a limpeza sai.
    if (g_learned.size() >= 16) g_learned.erase(g_learned.begin());
    g_learned.push_back({src, kind, frame});
    REXLOG_INFO("Renut: {} desligado: entrada {:08X} (resolve com limpeza do mesmo alvo) aprendida",
                kind == 0 ? "FXAA" : "profundidade de campo", src);
    return false;
  }
  if (!same_target && g_logs < 8) {
    ++g_logs;
    REXLOG_INFO("Renut: {} desligado: draw mantido, entrada {:08X} {}", kind == 0 ? "FXAA" : "profundidade de campo",
                src, r ? "de outro alvo" : "sem resolve neste frame");
  }
  return false;
}

}  // namespace swordman::renut_effects
