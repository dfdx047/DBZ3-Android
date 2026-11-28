// Renut (renderizador nativo de Direct3D do mgr-nx-deko) no Dragon Fury, a partir da cola do Dragon Burst (que vem da
// do Zandatsu): a escolha no arranque e os hooks que o Renut partilha com a cola (Swap e DrawIndexedVertices), nos
// enderecos de cada Budokai (budokai_hook_map.h, docs/renut/HOOKMAP_BUDOKAI.md). Compilado so com DF_RENUT
// (cmake/renut.cmake), uma vez por jogo (RENUT_GAME_B3 / RENUT_GAME_B1).
// O nome das cvars e o do Zandatsu (swordman_*), o mesmo Renut.
//
// swordman_renderer = xenos: o Xenia emulado de sempre; todos os hooks do Renut chamam a funcao original.
// swordman_renderer = renut: o Direct3D do jogo corre no Renut (plume/Vulkan), sem anel PM4 nem EDRAM.

#include <atomic>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <string>

#include <dlfcn.h>
#include <sched.h>

#include <adrenotools/driver.h>

#include <rex/cvar.h>
#include <rex/hook.h>
#include <rex/ppc.h>

#include <rex/logging.h>

#include "renut_engine/gpu/sa2_renut_yield.h"
#include "renut_engine/gpu/backend/render_thread.h"

REXCVAR_DECLARE(std::string, present_effect);  // SDK (ui/presenter.cpp)
REXCVAR_DECLARE(std::string, swordman_renut_bc_decode);  // Renut (renut/0020): texturas BC sem suporte do driver
REXCVAR_DECLARE(bool, swordman_renut_d24s8);  // Renut (renut/0013): profundidade 24-bit unorm + stencil
REXCVAR_DECLARE(bool, swordman_renut_resolve_mips_lazy);  // Renut (renut/0021): mips de resolve sob demanda

REXCVAR_DEFINE_STRING(swordman_renderer, "xenos", "SwordMan",
                      "Renderizador, escolhido no arranque. xenos = GPU do Xbox emulada (Xenia, plugin xenos). "
                      "renut = Direct3D do jogo nativo no Renut do mgr-nx-deko (plume, Vulkan)")
    .allowed({"xenos", "renut"})
    // Lido uma vez no arranque (banjo::renut_gpu::Active, latched); o menu do jogo muda-o para o proximo arranque e o
    // SaveConfig grava-o (com kInitOnly a mudanca era recusada e o SaveConfig voltava a escrever o valor antigo).
    .lifecycle(rex::cvar::Lifecycle::kRequiresRestart);
// A escolha do jogador (auto|renut|xenos), do launcher (GameConfig.renderer) e do menu do jogo: so guardada.
REXCVAR_DEFINE_STRING(swordman_renderer_choice, "auto", "SwordMan",
                      "Renderizador escolhido pelo jogador (auto = Renut); o launcher tira dele o swordman_renderer")
    .allowed({"auto", "renut", "xenos"});

REXCVAR_DEFINE_BOOL(mgr_renut_diag_original_draw, false, "MGR/Diagnostics",
                    "Renut: corre tambem o Draw original do jogo antes do do Renut (diagnostico)");

// Frames apresentados pelo jogo no modo Renut (o VdSwap do SDK nao e chamado: o Renut substitui o D3DDevice_Swap).
std::atomic<uint64_t> g_sa2_game_frames{0};

void DragonFuryFramePoint(uint8_t* base);  // android_hooks.cpp: base da memoria e ponto de pausa dos menus do app
bool DragonFuryWaitForeground();           // android_hooks.cpp: para enquanto o jogo esta fora da tela
void SwordManRenutShotOnSwap();          // abaixo
void SwordManRenutOverlayStatsOnSwap();  // abaixo
void SwordManRenutPlaceMainThreadOnSwap();  // abaixo

// Jogo fora da tela: o render thread do Renut espera sem acordar a cada 2 ms.
extern "C" void dragonfury_renut_background(bool background) {
  renut::gpu::render_thread::SetBackground(background);
}

REX_EXTERN(RENUT_IMP(RENUT_SUB_SWAP));
REX_HOOK_RAW(RENUT_SUB_SWAP) {  // D3DDevice_Swap (MGR sub_826B3510)
  if (banjo::renut_gpu::Active()) {
    // No Renut o CBlocker::Check (android_hooks.cpp) nao corre a cada frame: a pausa e a base ficam aqui.
    DragonFuryFramePoint(base);
    DragonFuryWaitForeground();
    SwordManRenutShotOnSwap();
    SwordManRenutOverlayStatsOnSwap();
    SwordManRenutPlaceMainThreadOnSwap();
    RENUT_NATIVE(RENUT_SUB_SWAP)(ctx, base);
    g_sa2_game_frames.fetch_add(1, std::memory_order_relaxed);
    return;
  }
  RENUT_IMP(RENUT_SUB_SWAP)(ctx, base);
}

REX_EXTERN(RENUT_IMP(RENUT_SUB_DRAW_INDEXED));
REX_HOOK_RAW(RENUT_SUB_DRAW_INDEXED) {  // D3DDevice_DrawIndexedVertices (MGR sub_826BCD40)
  if (banjo::renut_gpu::Active()) {
    if (REXCVAR_GET(mgr_renut_diag_original_draw)) {
      const PPCContext arguments = ctx;
      RENUT_IMP(RENUT_SUB_DRAW_INDEXED)(ctx, base);
      ctx = arguments;
    }
    RENUT_NATIVE(RENUT_SUB_DRAW_INDEXED)(ctx, base);
    return;
  }
  RENUT_IMP(RENUT_SUB_DRAW_INDEXED)(ctx, base);
}
// ---------------------------------------------------------------------------------------------------------------
// O que o Renut le da cola do SA2 deles (app/src/cpu/sa2_enhancements.cpp, me/sa2_render_mode.cpp, sa2_capture.cpp).
// Esses ficheiros trazem a maquinaria do SA2 (autoverificacao do codegen, contadores do SDK deles, captura de video);
// aqui so o que o renderizador chama, com os padroes deles.
// ---------------------------------------------------------------------------------------------------------------

#include "cpu/sa2_enhancements.h"
#include "me/sa2_render_mode.h"
#include "sa2_capture.h"

REXCVAR_DEFINE_INT32(sa2_render_height_handheld, 720, "SwordMan",
                     "Renut: altura de render (720 = os 1280x720 do jogo). Multiplos de 180 de 360 a 2160; a largura "
                     "segue a 16:9")
    .range(180, 4320)
    .lifecycle(rex::cvar::Lifecycle::kHotReload);

namespace sa2::enh {
// sa2_cpu_enhancements / sa2_noncpu_enhancements, ligados por padrao no deles: cada melhoria do Renut segue a sua
// propria cvar.
bool CpuMaster() { return true; }
bool NonCpuMaster() { return true; }
}  // namespace sa2::enh

namespace sa2::render {
// Sem modo "docked" no Android: sempre a altura de sa2_render_height_handheld.
bool Docked() { return false; }
int32_t RenderHeightOf(bool) { return REXCVAR_GET(sa2_render_height_handheld); }
void OnPresented(uint64_t) {}
}  // namespace sa2::render

namespace sa2::capture {
// Sem a captura de video em lockstep do PC deles (a do SwordMan e a do AutoPilot).
bool RenutLockstepOn() { return false; }
void RenutLockstepFrame(uint64_t, const rex::ui::RawImage*) {}
}  // namespace sa2::capture

// ---------------------------------------------------------------------------------------------------------------
// Driver Vulkan do plume (patch renut/0006): o mesmo que o SDK carrega para o Xenia (vulkan_instance.cpp,
// Dbz3OpenCustomVulkanDriver): o GameActivity define REX_VULKAN_DRIVER_DIR/NAME (aba Drivers, Turnip) e
// REX_NATIVE_LIB_DIR; sem elas, ou se falhar, o plume usa o libvulkan do sistema.
// ---------------------------------------------------------------------------------------------------------------
static void* OpenVulkanDriver();

// Uma so abertura por processo (a verificacao de funcoes e o plume usam o mesmo driver).
extern "C" void* plume_android_vulkan_library() {
  static void* const handle = OpenVulkanDriver();
  return handle;
}

static void* OpenVulkanDriver() {
  const char* driver_dir = std::getenv("REX_VULKAN_DRIVER_DIR");
  const char* driver_name = std::getenv("REX_VULKAN_DRIVER_NAME");
  const char* hook_dir = std::getenv("REX_NATIVE_LIB_DIR");
  if (!driver_dir || !*driver_dir || !driver_name || !*driver_name || !hook_dir || !*hook_dir) {
    REXLOG_INFO("Renut: driver Vulkan do sistema");
    return nullptr;
  }
  std::string dir(driver_dir), hooks(hook_dir);
  if (dir.back() != '/') dir += '/';
  if (hooks.back() != '/') hooks += '/';
  void* handle = adrenotools_open_libvulkan(RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, nullptr, hooks.c_str(), dir.c_str(),
                                            driver_name, nullptr, nullptr);
  if (handle) {
    REXLOG_INFO("Renut: driver Vulkan alternativo {}{}", dir, driver_name);
  } else {
    const char* error = dlerror();
    REXLOG_ERROR("Renut: o driver alternativo {}{} falhou a carregar ({}); a usar o do sistema", dir, driver_name,
                 error ? error : "sem detalhe");
  }
  return handle;
}

// ---------------------------------------------------------------------------------------------------------------
// Diagnostico: swordman_renut_shot_s = N grava, N segundos apos o primeiro Swap, a imagem que o Renut apresenta
// (renut::gpu::CaptureFrame: a mesma passagem de scan-out, para um alvo fora da swapchain) em logs/renut_shot.ppm.
// ---------------------------------------------------------------------------------------------------------------
#include <chrono>
#include <fstream>
#include <thread>

#include <rex/main_android.h>

#include "renut_engine/gpu/banjo_renut_capture.h"

REXCVAR_DEFINE_INT32(swordman_renut_shot_s, 0, "SwordMan",
                     "Renut (diagnostico): segundos apos o primeiro frame para gravar logs/renut_shot.ppm; 0 = nunca");

void SwordManRenutShotOnSwap() {
  static std::atomic<bool> started{false};
  const int32_t seconds = REXCVAR_GET(swordman_renut_shot_s);
  if (seconds <= 0 || started.exchange(true)) return;
  std::thread([seconds] {
    std::this_thread::sleep_for(std::chrono::seconds(seconds));
    rex::ui::RawImage image;
    if (!renut::gpu::CaptureFrame(image, 2000)) {
      REXLOG_WARN("Renut: captura falhou (nenhum frame apresentado em 2 s)");
      return;
    }
    const auto path = rex::GetAndroidAppDirectory() / "logs" / "renut_shot.ppm";
    std::ofstream out(path, std::ios::binary);
    out << "P6\n" << image.width << " " << image.height << "\n255\n";
    uint64_t sum = 0;
    for (uint32_t y = 0; y < image.height; ++y) {
      const uint8_t* row = image.data.data() + y * image.stride;
      for (uint32_t x = 0; x < image.width; ++x) {
        out.write(reinterpret_cast<const char*>(row + x * 4), 3);
        sum += row[x * 4] + row[x * 4 + 1] + row[x * 4 + 2];
      }
    }
    REXLOG_INFO("Renut: captura {}x{} em {} (media {:.1f})", image.width, image.height, path.string(),
                double(sum) / (3.0 * image.width * image.height));
  }).detach();
}

// ---------------------------------------------------------------------------------------------------------------
// O que os shaders traduzidos e o plume assumem sem verificar (docs/renut-port-analysis.md 5.2). Corre no
// OnPreSetup, antes de qualquer superficie: sem estas funcoes o jogo fecha (db_renut_app.h), com a lista do que falta no log.
// ---------------------------------------------------------------------------------------------------------------
#define VK_NO_PROTOTYPES
#include <vulkan/vulkan.h>

namespace plume {
void SetAndroidClearFold(bool enabled);  // renut/0106 (o 0027 do Zandatsu)
}
namespace renut::gpu {
void SetPointSpriteUbo(bool on);  // renut/0108
void SetTextureDescriptorCount(uint32_t count);  // renut/0212
void SetForceDepth24Fallback(bool on);  // renut/0212
}

// O Renut sem shaderInt64 (o driver da Qualcomm no Adreno 650 nao o tem): nos shaders so o point_sprite_gs (endereco de
// 64 bits do SharedConstants) e o bc_decode_cs (so sem BC nativo, ou seja na Mali) o usam. Sem ele, os point sprites
// leem o SharedConstants do UBO do set 7 (renut/0108), sozinho: o Renut so exige shaderInt64 quando nao ha BC nativo.
// O driver da Qualcomm so liga 4 descriptor sets: o layout dos draws junta as texturas e os samplers (renut/0109).
// Ligado, usa a variante do UBO mesmo com shaderInt64 (teste).
REXCVAR_DEFINE_BOOL(swordman_renut_point_ubo, false, "SwordMan",
                    "Renut: point sprites a ler o SharedConstants do UBO mesmo com shaderInt64 (sem ele e sempre assim)")
    .lifecycle(rex::cvar::Lifecycle::kInitOnly);
REXCVAR_DEFINE_BOOL(swordman_renut_clear_fold, true, "SwordMan",
                    "Renut: um clear do alvo inteiro antes do primeiro draw do passe abre o passe com loadOp CLEAR (a GPU "
                    "por blocos nao le o alvo da memoria); false = clear dentro do passe, como antes")
    .lifecycle(rex::cvar::Lifecycle::kInitOnly);

bool SwordManRenutDeviceSupported(std::string* why) {
  plume::SetAndroidClearFold(REXCVAR_GET(swordman_renut_clear_fold));
  void* library = plume_android_vulkan_library();
  if (!library) library = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
  auto get_instance_proc = library ? reinterpret_cast<PFN_vkGetInstanceProcAddr>(
                                         dlsym(library, "vkGetInstanceProcAddr"))
                                   : nullptr;
  if (!get_instance_proc) {
    REXLOG_ERROR("Renut: sem driver Vulkan");
    if (why) *why = "vulkan";
    return false;
  }
  auto create_instance =
      reinterpret_cast<PFN_vkCreateInstance>(get_instance_proc(nullptr, "vkCreateInstance"));
  VkApplicationInfo app{VK_STRUCTURE_TYPE_APPLICATION_INFO};
  app.apiVersion = VK_API_VERSION_1_2;
  VkInstanceCreateInfo info{VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
  info.pApplicationInfo = &app;
  VkInstance instance = VK_NULL_HANDLE;
  if (!create_instance) {
    REXLOG_ERROR("Renut: sem vkCreateInstance");
    if (why) *why = "vulkan";
    return false;
  }
  if (create_instance(&info, nullptr, &instance) != VK_SUCCESS) {
    app.apiVersion = VK_API_VERSION_1_1;
    if (create_instance(&info, nullptr, &instance) != VK_SUCCESS) {
      REXLOG_ERROR("Renut: vkCreateInstance (Vulkan 1.2/1.1) falhou");
      if (why) *why = "vulkan-1.1";
      return false;
    }
  }
#define SM_VK(name) auto name = reinterpret_cast<PFN_##name>(get_instance_proc(instance, #name))
  SM_VK(vkDestroyInstance);
  SM_VK(vkEnumeratePhysicalDevices);
  SM_VK(vkGetPhysicalDeviceFeatures2);
  SM_VK(vkGetPhysicalDeviceProperties2);
  SM_VK(vkGetPhysicalDeviceFormatProperties);
#undef SM_VK
  uint32_t count = 1;
  VkPhysicalDevice device = VK_NULL_HANDLE;
  vkEnumeratePhysicalDevices(instance, &count, &device);
  std::string missing;
  if (!device) {
    missing = " dispositivo";
  } else {
    // Usar as structs de extensao (VK_EXT_descriptor_indexing, VK_KHR_buffer_device_address, VK_KHR_driver_properties)
    // em vez de VkPhysicalDeviceVulkan12Features/Properties: funcionam tanto em drivers Vulkan 1.1 com extensoes
    // (ex. Qualcomm Adreno 619/650 e Mali-G57 Helio G96) quanto em Vulkan 1.2+. O plume_vulkan.cpp usa as mesmas.
    VkPhysicalDeviceBufferDeviceAddressFeatures bda{
        VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_BUFFER_DEVICE_ADDRESS_FEATURES};
    VkPhysicalDeviceDescriptorIndexingFeatures di{
        VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DESCRIPTOR_INDEXING_FEATURES, &bda};
    VkPhysicalDeviceFeatures2 f{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2, &di};
    vkGetPhysicalDeviceFeatures2(device, &f);

    VkPhysicalDeviceDriverProperties drv{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES};
    VkPhysicalDeviceDescriptorIndexingProperties dip{
        VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DESCRIPTOR_INDEXING_PROPERTIES, &drv};
    VkPhysicalDeviceProperties2 p{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2, &dip};
    vkGetPhysicalDeviceProperties2(device, &p);

    VkFormatProperties d32s8{};
    vkGetPhysicalDeviceFormatProperties(device, VK_FORMAT_D32_SFLOAT_S8_UINT, &d32s8);
    VkFormatProperties d24s8{};
    vkGetPhysicalDeviceFormatProperties(device, VK_FORMAT_D24_UNORM_S8_UINT, &d24s8);
    const bool has_d32s8 = (d32s8.optimalTilingFeatures & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) != 0;
    const bool has_d24s8 = (d24s8.optimalTilingFeatures & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) != 0;
    const auto need = [&](bool ok, const char* what) {
      if (!ok) missing += std::string(" ") + what;
    };
    need(bda.bufferDeviceAddress, "bufferDeviceAddress");
    // Point sprites passam ao UBO sem shaderInt64 (renut/0108); sem shaderInt64 e sem BC nativo, a descompressao BC
    // passa automaticamente para CPU (nao precisa de shaderInt64 nem bloqueia o dispositivo).
    renut::gpu::SetPointSpriteUbo(REXCVAR_GET(swordman_renut_point_ubo) || !f.features.shaderInt64);
    if (!f.features.shaderInt64 && !f.features.textureCompressionBC &&
        REXCVAR_GET(swordman_renut_bc_decode) != "native") {
      REXCVAR_SET(swordman_renut_bc_decode, std::string("cpu"));
      REXLOG_INFO("Renut: sem shaderInt64 nem BC nativo; texturas BC descomprimidas na CPU");
    }
    need(di.runtimeDescriptorArray && di.descriptorBindingPartiallyBound &&
             di.descriptorBindingVariableDescriptorCount && di.descriptorBindingSampledImageUpdateAfterBind,
         "descriptorIndexing");
    const uint32_t max_tex_descriptors =
        std::min(dip.maxDescriptorSetUpdateAfterBindSampledImages, dip.maxPerStageDescriptorUpdateAfterBindSampledImages);
    need(max_tex_descriptors >= 2048, "2048-texturas");
    if (max_tex_descriptors >= 2048) {
      const uint32_t chosen = std::min<uint32_t>(8192u, max_tex_descriptors);
      renut::gpu::SetTextureDescriptorCount(chosen);
      if (chosen < 8192u) {
        REXLOG_INFO("Renut: tabela bindless ajustada para {} texturas (limite do driver)", chosen);
      }
    }
    // Identificacao das familias de GPU para afinacao automatica (Mali, Adreno/Qualcomm, Turnip, Xclipse/AMD).
    const bool is_mali = p.properties.vendorID == 0x13B5;
    const bool is_adreno = p.properties.vendorID == 0x5143;
    const bool is_turnip = drv.driverID == VK_DRIVER_ID_MESA_TURNIP ||
                           std::strstr(p.properties.deviceName, "Turnip") != nullptr;
    const bool is_xclipse = std::strstr(p.properties.deviceName, "Xclipse") != nullptr ||
                            p.properties.vendorID == 0x1002 || p.properties.vendorID == 0x144D;
    const bool radv_xclipse = is_xclipse && drv.driverID == VK_DRIVER_ID_MESA_RADV;
    // RADV nas Xclipse (Samsung/AMD): BC4/BC5/BC7 emulados pelo driver (convertidos para EAC/BC3, e uma copia de volta
    // devolve o convertido): auto -> descompressao por compute, exata.
    if (radv_xclipse && REXCVAR_GET(swordman_renut_bc_decode) == "auto") {
      REXCVAR_SET(swordman_renut_bc_decode, std::string("compute"));
      REXLOG_INFO("Renut: RADV na Xclipse, texturas BC descomprimidas por compute (swordman_renut_bc_decode)");
    } else if (is_xclipse) {
      REXLOG_INFO("Renut: Xclipse (driverID {}, BC nativo {}); profundidade mantida em D32S8",
                  static_cast<uint32_t>(drv.driverID), f.features.textureCompressionBC ? "sim" : "nao");
    }
    if (!f.features.textureCompressionBC) {
      REXLOG_INFO("Renut: o driver nao tem texturas BC; descomprimidas no upload (swordman_renut_bc_decode = {})",
                  REXCVAR_GET(swordman_renut_bc_decode));
    }
    // Mali (IDVS): sem vertexPipelineStoresAndAtomics, porque o vertex shader pode correr mais de uma vez por vertice. O
    // memexport dos vertex shaders do jogo so faz escritas simples (o mesmo valor no mesmo sitio), sem atomicos: repetir
    // nao muda o resultado. Aviso em vez de recusa (o Renut fora do Adreno e experimental, escolha do jogador).
    if (!f.features.vertexPipelineStoresAndAtomics) {
      REXLOG_WARN("Renut: o driver nao tem vertexPipelineStoresAndAtomics (memexport nos vertex shaders sem garantia)");
    }
    need(has_d32s8 || has_d24s8, "D32S8/D24S8");
    if (!has_d32s8 && has_d24s8) {
      renut::gpu::SetForceDepth24Fallback(true);
      REXCVAR_SET(swordman_renut_d24s8, true);
      REXLOG_INFO("Renut: driver sem D32S8; a usar D24_UNORM_S8_UINT como fallback");
    } else if (has_d24s8 && !is_xclipse && std::getenv("REX_SWORDMAN_RENUT_D24S8") == nullptr) {
      // Mali e driver Qualcomm (Adreno): D24S8 usa metade da largura de banda do D32S8 (4 vs 8 bytes/px).
      // Xclipse (AMD RDNA) nao tem D24S8 nativo; Turnip fica em D32S8 para evitar hangs conhecidos com discard.
      if (is_mali || (is_adreno && !is_turnip)) {
        REXCVAR_SET(swordman_renut_d24s8, true);
        REXLOG_INFO("Renut: D24_UNORM_S8_UINT ligado automaticamente ({})", is_mali ? "Mali" : "Adreno/Qualcomm");
      }
    }
    // Mips de resolve sob demanda (renut/0021): evita gerar mips nunca amostrados em alvos menores (ganho a 1080p+).
    if (std::getenv("REX_SWORDMAN_RENUT_RESOLVE_MIPS_LAZY") == nullptr) {
      REXCVAR_SET(swordman_renut_resolve_mips_lazy, true);
    }
    // Adreno 710/720 com o driver Qualcomm (Galaxy A36, driver 0800.58, issue #9): SIGBUS ao abrir o Renut no Zandatsu.
    // Ja nao se troca para o Xenia aqui (29/10, decisao do dono): se fechar, o launcher mostra o aviso e pergunta.
    // O layout dos draws do Renut usa 8 descriptor sets (texturas 2D/3D/cubo/array, samplers, 3 de constantes). A Mali-G57
    // (r40) so liga 7 e o driver corrompe a pilha em vez de falhar no vkCreatePipelineLayout: abaixo de 8 o Renut compacta
    // o layout em 5 (renut/0020, SetDrawSetsCompact). No Adreno nao: o Turnip diz 4 mas sempre ligou os 8.
    if (!is_adreno) {
      need(p.properties.limits.maxBoundDescriptorSets >= 5, "5-descriptor-sets");
    }
    REXLOG_INFO("Renut: limites maxBoundDescriptorSets {} maxPerStageDescriptorUpdateAfterBindSampledImages {} "
                "maxDescriptorSetUpdateAfterBindSampledImages {} maxPerStageUpdateAfterBindResources {} "
                "maxDescriptorSetUpdateAfterBindUniformBuffersDynamic {} maxPushConstantsSize {}",
                p.properties.limits.maxBoundDescriptorSets, dip.maxPerStageDescriptorUpdateAfterBindSampledImages,
                dip.maxDescriptorSetUpdateAfterBindSampledImages, dip.maxPerStageUpdateAfterBindResources,
                dip.maxDescriptorSetUpdateAfterBindUniformBuffersDynamic, p.properties.limits.maxPushConstantsSize);
    REXLOG_INFO("Renut: {} (Vulkan {}.{}), geometryShader {}", p.properties.deviceName,
                VK_API_VERSION_MAJOR(p.properties.apiVersion), VK_API_VERSION_MINOR(p.properties.apiVersion),
                f.features.geometryShader ? "sim" : "nao (retangulos e point sprites ficam errados)");
  }
  vkDestroyInstance(instance, nullptr);
  if (!missing.empty()) {
    REXLOG_ERROR("Renut: o driver nao tem{}", missing);
    if (why) *why = missing.substr(1);
    return false;
  }
  return true;
}

// ---------------------------------------------------------------------------------------------------------------
// Overlay de depuracao do SDK no modo Renut: no Xenia o command processor conta os swaps e diz a resolucao; aqui e o
// Swap do Renut. O "Upscaler" vem do SDK 0175: o present do Renut escala o frame para o ecra (bilinear), sem o FSR
// do presenter do Xenia.
// ---------------------------------------------------------------------------------------------------------------
#include <rex/perf/frame_rate.h>

void SwordManRenutOverlayStatsOnSwap() {
  static const bool once = [] {
    const int32_t height = REXCVAR_GET(sa2_render_height_handheld);
    rex::perf::RecordGuestFrontbuffer(1280, 720);
    const uint32_t percent = uint32_t(height > 0 ? height * 100 / 720 : 100);
    rex::perf::SetDrawResolutionScale(1, 1, 1, 1);
    REXLOG_INFO("Renut: render a {}% dos 1280x720 ({}p)", percent, height);
    return true;
  }();
  (void)once;
  // O filtro do passe final (renut/0019: FSR 1, CAS), ao vivo: o menu muda present_effect com o jogo a correr.
  static std::string shown;
  const std::string &effect = REXCVAR_GET(present_effect);
  if (effect != shown) {
    shown = effect;
    rex::perf::SetUpscalerOverride(effect == "fsr"   ? "Renut \xC2\xB7 AMD FSR 1"
                                   : effect == "cas" ? "Renut \xC2\xB7 AMD CAS"
                                                     : "Renut \xC2\xB7 bilinear");
  }
  rex::perf::RecordGuestSwap();
}

// ---------------------------------------------------------------------------------------------------------------
// Núcleos da thread principal do jogo (a do Swap) e da thread de render do Renut (patch renut/0011).
// swordman_renut_cores: 0 = o escalonador decide (como antes); 1 = as duas nos núcleos grandes, livres entre eles;
// 2 = a principal no núcleo mais rápido e a de render nos outros grandes (nunca no mesmo). Núcleos lidos do
// cpufreq: "grandes" = máximo acima do mais lento (no SD865: 4-6 A77 a 2,42 GHz e 7 A77 a 2,84 GHz).
// ---------------------------------------------------------------------------------------------------------------
#include <fstream>
#include <vector>

REXCVAR_DEFINE_INT32(swordman_renut_cores, 1, "SwordMan",
                     "Renut: núcleos da thread principal e da de render. 0 = livres; 1 = as duas nos núcleos grandes "
                     "(padrão em SoCs big.LITTLE); 2 = principal no mais rápido, render nos outros grandes")
    .range(0, 2)
    .lifecycle(rex::cvar::Lifecycle::kInitOnly);

namespace {

struct CoreSets {
  cpu_set_t big{};      // todos os grandes
  cpu_set_t fastest{};  // o de frequência mais alta
  cpu_set_t others{};   // grandes sem o mais rápido
  bool ok = false;
};

// Desligada (perfis de desempenho, núcleos desligados pelo sistema): fica de fora.
bool CoreOnline(int cpu) {
  if (cpu == 0) return true;
  std::ifstream f("/sys/devices/system/cpu/cpu" + std::to_string(cpu) + "/online");
  int on = 1;
  return !(f >> on) || on != 0;
}

const CoreSets& Cores() {
  static const CoreSets sets = [] {
    CoreSets out;
    std::vector<long> freq;
    for (int cpu = 0; cpu < CPU_SETSIZE; ++cpu) {
      std::ifstream f("/sys/devices/system/cpu/cpu" + std::to_string(cpu) + "/cpufreq/cpuinfo_max_freq");
      long khz = 0;
      if (!(f >> khz)) break;
      freq.push_back(khz);
    }
    if (freq.size() < 2) return out;
    long lo = freq[0], hi = freq[0];
    int fastest = 0;
    for (size_t i = 0; i < freq.size(); ++i) {
      lo = std::min(lo, freq[i]);
      if (freq[i] > hi) { hi = freq[i]; fastest = int(i); }
    }
    if (hi == lo) return out;
    // Só os ligados: o mais rápido e os grandes entre eles (um desligado como "grande" deixava a thread solta).
    hi = 0;
    fastest = -1;
    for (size_t i = 0; i < freq.size(); ++i) {
      if (freq[i] > lo && CoreOnline(int(i)) && freq[i] > hi) { hi = freq[i]; fastest = int(i); }
    }
    if (fastest < 0) return out;
    CPU_ZERO(&out.big); CPU_ZERO(&out.fastest); CPU_ZERO(&out.others);
    CPU_SET(fastest, &out.fastest);
    for (size_t i = 0; i < freq.size(); ++i) {
      if (freq[i] > lo && CoreOnline(int(i))) {
        CPU_SET(int(i), &out.big);
        if (int(i) != fastest) CPU_SET(int(i), &out.others);
      }
    }
    // Um só núcleo grande: as duas partilham-no (melhor que um pequeno).
    if (CPU_COUNT(&out.others) == 0) out.others = out.fastest;
    out.ok = true;
    return out;
  }();
  return sets;
}

void PlaceCurrentThread(const char* what, bool main_thread) {
  const int32_t mode = REXCVAR_GET(swordman_renut_cores);
  const CoreSets& c = Cores();
  if (mode == 0 || !c.ok) return;
  const cpu_set_t& set = mode == 1 ? c.big : (main_thread ? c.fastest : c.others);
  const bool ok = sched_setaffinity(0, sizeof(set), &set) == 0;
  std::string list;
  for (int cpu = 0; cpu < CPU_SETSIZE; ++cpu)
    if (CPU_ISSET(cpu, &set)) list += (list.empty() ? "" : ",") + std::to_string(cpu);
  REXLOG_INFO("Renut: {} nos núcleos {}{}", what, list, ok ? "" : " (recusado)");
}

}  // namespace

extern "C" void swordman_renut_render_thread_start() { PlaceCurrentThread("thread de render", false); }

void SwordManRenutPlaceMainThreadOnSwap() {
  static const bool once = (PlaceCurrentThread("thread principal do jogo", true), true);
  (void)once;
}

// ---------------------------------------------------------------------------------------------------------------
// GPU perdida no Renut (renut/0026 no plume): VK_ERROR_DEVICE_LOST marca a perda; a thread que ia submeter fica parada
// (no kgsl, um submit depois de um hang fecha o jogo com SIGSEGV) e o jogo fecha com o motivo no log e em
// gpu_lost.txt: o launcher mostra o aviso de crash (Exportar logs).
// ---------------------------------------------------------------------------------------------------------------
#include <rex/main_android.h>

namespace {
std::atomic<bool> g_gpu_lost{false};
}  // namespace

// Dragon Fury (renut/0208, plume): os binds e unbinds de enderecos da GPU desde o arranque (diagnostico do device lost).
extern "C" const char* plume_android_binding_dump();

namespace swordman::gpu_reset {
void Trigger(const char* reason) {
  if (g_gpu_lost.exchange(true)) return;
  REXLOG_ERROR("Renut: GPU perdida ({}): o jogo fecha", reason);
  if (FILE* f = std::fopen((rex::GetAndroidAppDirectory() / "gpu_lost.txt").c_str(), "w")) {
    std::fputs(reason, f);
    std::fputs("\n", f);
    std::fclose(f);
  }
  if (FILE* f = std::fopen((rex::GetAndroidAppDirectory() / "gpu_bindings.txt").c_str(), "w")) {
    std::fputs(plume_android_binding_dump(), f);
    std::fclose(f);
  }
  // O mapa de memoria do processo no momento (o endereco da falha da GPU, com a Mali, e um endereco do processo).
  if (FILE* in = std::fopen("/proc/self/maps", "r")) {
    if (FILE* out = std::fopen((rex::GetAndroidAppDirectory() / "gpu_maps.txt").c_str(), "w")) {
      char buf[4096];
      size_t n;
      while ((n = std::fread(buf, 1, sizeof(buf), in)) > 0) std::fwrite(buf, 1, n, out);
      std::fclose(out);
    }
    std::fclose(in);
  }
  rex::FlushLogging();
  std::_Exit(4);
}
}  // namespace swordman::gpu_reset

extern "C" void zandatsu_gpu_gate() {
  while (g_gpu_lost.load(std::memory_order_acquire)) std::this_thread::sleep_for(std::chrono::milliseconds(100));
}

extern "C" void zandatsu_gpu_lost(const char* call) {
  swordman::gpu_reset::Trigger((std::string("VK_ERROR_DEVICE_LOST em ") + call).c_str());
}
