/* The Vulkan side of Present: instance, the window surface (SDL3), device, swap chain, and one frame per Present.
 *
 * What it does (first version): opens Vulkan 1.1 on the game's window and shows, on every Present, the colour the
 * game last cleared its back buffer with; draws are counted. It uses only Vulkan 1.1 core and VK_KHR_swapchain, so
 * the same code runs on every phone GPU later.
 * What it does not do yet: draw the game's geometry (needs the SM3 shader translation and pipelines: next step).
 */
#include <SDL3/SDL.h>
#include <SDL3/SDL_vulkan.h>
#include <stdlib.h>
#include <string.h>
#include <vulkan/vulkan.h>

#include "../d3d9/d3d9.h"

extern SDL_Window *g_window;

static VkInstance inst;
static VkSurfaceKHR surf;
static VkPhysicalDevice gpu;
static VkDevice dev;
static VkQueue queue;
static uint32_t qfam;
static VkSwapchainKHR swap;
static VkImage images[8];
static uint32_t nimages;
static VkExtent2D extent;
static VkCommandPool pool;
static VkCommandBuffer cmd[2];
static VkSemaphore sem_acquire[2], sem_done[2];
static VkFence fence[2];
static uint32_t frame;
static float clear_rgba[4] = {0, 0, 0, 1};
static int ready;

#define VKCHECK(x) do { VkResult _r = (x); if (_r != VK_SUCCESS) hle_fatal("%s failed: %d", #x, (int)_r); } while (0)

static void make_swapchain(void) {
    VkSurfaceCapabilitiesKHR caps;
    vkGetPhysicalDeviceSurfaceCapabilitiesKHR(gpu, surf, &caps);
    extent = caps.currentExtent;
    if (extent.width == 0xFFFFFFFFu) { int w, h; SDL_GetWindowSizeInPixels(g_window, &w, &h); extent.width = (uint32_t)w; extent.height = (uint32_t)h; }
    uint32_t nf = 0;
    vkGetPhysicalDeviceSurfaceFormatsKHR(gpu, surf, &nf, NULL);
    VkSurfaceFormatKHR fmts[64];
    if (nf > 64) nf = 64;
    vkGetPhysicalDeviceSurfaceFormatsKHR(gpu, surf, &nf, fmts);
    VkSurfaceFormatKHR fmt = fmts[0];
    for (uint32_t i = 0; i < nf; i++)
        if (fmts[i].format == VK_FORMAT_B8G8R8A8_UNORM || fmts[i].format == VK_FORMAT_R8G8B8A8_UNORM) { fmt = fmts[i]; break; }
    VkSwapchainCreateInfoKHR ci = {VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR};
    ci.surface = surf;
    ci.minImageCount = caps.minImageCount + 1 <= (caps.maxImageCount ? caps.maxImageCount : 8) ? caps.minImageCount + 1 : caps.minImageCount;
    ci.imageFormat = fmt.format;
    ci.imageColorSpace = fmt.colorSpace;
    ci.imageExtent = extent;
    ci.imageArrayLayers = 1;
    ci.imageUsage = VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
    ci.imageSharingMode = VK_SHARING_MODE_EXCLUSIVE;
    ci.preTransform = caps.currentTransform;
    ci.compositeAlpha = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;   /* opaque: the alpha the game writes must not show */
    ci.presentMode = VK_PRESENT_MODE_FIFO_KHR;                /* always available; 60 Hz pacing like the original */
    ci.clipped = VK_TRUE;
    ci.oldSwapchain = swap;
    VkSwapchainKHR ns;
    VKCHECK(vkCreateSwapchainKHR(dev, &ci, NULL, &ns));
    if (swap) vkDestroySwapchainKHR(dev, swap, NULL);
    swap = ns;
    nimages = 8;
    vkGetSwapchainImagesKHR(dev, swap, &nimages, images);
}

int r_init(uint32_t w, uint32_t h) {
    (void)w; (void)h;
    if (ready) return 0;
    if (!g_window) hle_fatal("r_init: no window yet");
    Uint32 next = 0;
    const char *const *exts = SDL_Vulkan_GetInstanceExtensions(&next);
    VkApplicationInfo app = {VK_STRUCTURE_TYPE_APPLICATION_INFO};
    app.pApplicationName = "USFIV-PC";
    app.apiVersion = VK_API_VERSION_1_1;
    VkInstanceCreateInfo ici = {VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
    ici.pApplicationInfo = &app;
    ici.enabledExtensionCount = next;
    ici.ppEnabledExtensionNames = exts;
    VKCHECK(vkCreateInstance(&ici, NULL, &inst));
    if (!SDL_Vulkan_CreateSurface(g_window, inst, NULL, &surf)) hle_fatal("SDL_Vulkan_CreateSurface: %s", SDL_GetError());
    uint32_t n = 8;
    VkPhysicalDevice gpus[8];
    vkEnumeratePhysicalDevices(inst, &n, gpus);
    for (uint32_t i = 0; i < n && !gpu; i++) {                /* prefer a discrete GPU with graphics + present */
        VkPhysicalDeviceProperties pr;
        vkGetPhysicalDeviceProperties(gpus[i], &pr);
        uint32_t nq = 16;
        VkQueueFamilyProperties qp[16];
        vkGetPhysicalDeviceQueueFamilyProperties(gpus[i], &nq, qp);
        for (uint32_t q = 0; q < nq; q++) {
            VkBool32 present = 0;
            vkGetPhysicalDeviceSurfaceSupportKHR(gpus[i], q, surf, &present);
            if ((qp[q].queueFlags & VK_QUEUE_GRAPHICS_BIT) && present &&
                (pr.deviceType == VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU || i == n - 1)) {
                gpu = gpus[i]; qfam = q;
                fprintf(stderr, "usf: Vulkan device: %s (API %u.%u)\n", pr.deviceName, VK_API_VERSION_MAJOR(pr.apiVersion),
                        VK_API_VERSION_MINOR(pr.apiVersion));
                break;
            }
        }
    }
    if (!gpu) hle_fatal("no Vulkan device can present to the window");
    float prio = 1.0f;
    VkDeviceQueueCreateInfo qci = {VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO};
    qci.queueFamilyIndex = qfam;
    qci.queueCount = 1;
    qci.pQueuePriorities = &prio;
    const char *dext[] = {VK_KHR_SWAPCHAIN_EXTENSION_NAME};
    VkDeviceCreateInfo dci = {VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO};
    dci.queueCreateInfoCount = 1;
    dci.pQueueCreateInfos = &qci;
    dci.enabledExtensionCount = 1;
    dci.ppEnabledExtensionNames = dext;
    VKCHECK(vkCreateDevice(gpu, &dci, NULL, &dev));
    vkGetDeviceQueue(dev, qfam, 0, &queue);
    make_swapchain();
    VkCommandPoolCreateInfo pci = {VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO};
    pci.flags = VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT;
    pci.queueFamilyIndex = qfam;
    VKCHECK(vkCreateCommandPool(dev, &pci, NULL, &pool));
    VkCommandBufferAllocateInfo cai = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO};
    cai.commandPool = pool;
    cai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
    cai.commandBufferCount = 2;
    VKCHECK(vkAllocateCommandBuffers(dev, &cai, cmd));
    for (int i = 0; i < 2; i++) {
        VkSemaphoreCreateInfo sci = {VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO};
        VkFenceCreateInfo fci = {VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};
        fci.flags = VK_FENCE_CREATE_SIGNALED_BIT;
        VKCHECK(vkCreateSemaphore(dev, &sci, NULL, &sem_acquire[i]));
        VKCHECK(vkCreateSemaphore(dev, &sci, NULL, &sem_done[i]));
        VKCHECK(vkCreateFence(dev, &fci, NULL, &fence[i]));
    }
    SDL_ShowWindow(g_window);
    ready = 1;
    return 0;
}

void r_clear(uint32_t flags, uint32_t color, float z, uint32_t stencil) {
    (void)z; (void)stencil;
    if ((flags & 1u) && g_dev.rt[0] == g_dev.backbuffer) {
        clear_rgba[0] = (float)((color >> 16) & 0xFF) / 255.0f;
        clear_rgba[1] = (float)((color >> 8) & 0xFF) / 255.0f;
        clear_rgba[2] = (float)(color & 0xFF) / 255.0f;
        clear_rgba[3] = 1.0f;
    }
}

void r_draw(int indexed, uint32_t prim, uint32_t base_vertex, uint32_t min_index, uint32_t num_vertices,
            uint32_t start, uint32_t count, uint32_t up_data, uint32_t up_stride, uint32_t up_indices, uint32_t up_ifmt) {
    (void)indexed; (void)prim; (void)base_vertex; (void)min_index; (void)num_vertices; (void)start; (void)count;
    (void)up_data; (void)up_stride; (void)up_indices; (void)up_ifmt;
    g_dev.draws++;
}

static void barrier(VkCommandBuffer cb, VkImage img, VkImageLayout from, VkImageLayout to) {
    VkImageMemoryBarrier b = {VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER};
    b.srcAccessMask = 0;
    b.dstAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
    b.oldLayout = from;
    b.newLayout = to;
    b.srcQueueFamilyIndex = b.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
    b.image = img;
    b.subresourceRange.aspectMask = VK_IMAGE_ASPECT_COLOR_BIT;
    b.subresourceRange.levelCount = 1;
    b.subresourceRange.layerCount = 1;
    vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT,
                         VK_PIPELINE_STAGE_TRANSFER_BIT | VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, 0, 0, NULL, 0, NULL, 1, &b);
}

void r_present(void) {
    if (!ready) return;
    uint32_t f = frame & 1u;
    vkWaitForFences(dev, 1, &fence[f], VK_TRUE, UINT64_MAX);
    uint32_t idx;
    VkResult r = vkAcquireNextImageKHR(dev, swap, UINT64_MAX, sem_acquire[f], VK_NULL_HANDLE, &idx);
    if (r == VK_ERROR_OUT_OF_DATE_KHR) { vkDeviceWaitIdle(dev); make_swapchain(); return; }
    vkResetFences(dev, 1, &fence[f]);
    VkCommandBuffer cb = cmd[f];
    vkResetCommandBuffer(cb, 0);
    VkCommandBufferBeginInfo bi = {VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};
    bi.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
    vkBeginCommandBuffer(cb, &bi);
    barrier(cb, images[idx], VK_IMAGE_LAYOUT_UNDEFINED, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL);
    VkClearColorValue col;
    memcpy(col.float32, clear_rgba, sizeof clear_rgba);
    VkImageSubresourceRange range = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
    vkCmdClearColorImage(cb, images[idx], VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, &col, 1, &range);
    barrier(cb, images[idx], VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, VK_IMAGE_LAYOUT_PRESENT_SRC_KHR);
    vkEndCommandBuffer(cb);
    VkPipelineStageFlags wait = VK_PIPELINE_STAGE_TRANSFER_BIT;
    VkSubmitInfo si = {VK_STRUCTURE_TYPE_SUBMIT_INFO};
    si.waitSemaphoreCount = 1; si.pWaitSemaphores = &sem_acquire[f]; si.pWaitDstStageMask = &wait;
    si.commandBufferCount = 1; si.pCommandBuffers = &cb;
    si.signalSemaphoreCount = 1; si.pSignalSemaphores = &sem_done[f];
    VKCHECK(vkQueueSubmit(queue, 1, &si, fence[f]));
    VkPresentInfoKHR pi = {VK_STRUCTURE_TYPE_PRESENT_INFO_KHR};
    pi.waitSemaphoreCount = 1; pi.pWaitSemaphores = &sem_done[f];
    pi.swapchainCount = 1; pi.pSwapchains = &swap; pi.pImageIndices = &idx;
    r = vkQueuePresentKHR(queue, &pi);
    if (r == VK_ERROR_OUT_OF_DATE_KHR || r == VK_SUBOPTIMAL_KHR) { vkDeviceWaitIdle(dev); make_swapchain(); }
    frame++;
    if (g_dev.frames % 120 == 0)
        fprintf(stderr, "usf: frame %u, %u draws so far, clear colour %.2f %.2f %.2f\n", g_dev.frames, g_dev.draws,
                clear_rgba[0], clear_rgba[1], clear_rgba[2]);
}
