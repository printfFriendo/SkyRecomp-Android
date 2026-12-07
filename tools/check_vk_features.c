#include <stdio.h>
#include <vulkan/vulkan.h>

int main() {
    VkApplicationInfo app = {
        .sType = VK_STRUCTURE_TYPE_APPLICATION_INFO,
        .pApplicationName = "check_vk",
        .apiVersion = VK_API_VERSION_1_1
    };
    VkInstanceCreateInfo ici = {
        .sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO,
        .pApplicationInfo = &app
    };
    VkInstance inst = VK_NULL_HANDLE;
    if (vkCreateInstance(&ici, NULL, &inst) != VK_SUCCESS) {
        printf("Failed to create instance\n");
        return 1;
    }

    uint32_t count = 1;
    VkPhysicalDevice phys = VK_NULL_HANDLE;
    vkEnumeratePhysicalDevices(inst, &count, &phys);

    VkPhysicalDeviceProperties props;
    vkGetPhysicalDeviceProperties(phys, &props);
    printf("Device: %s\n", props.deviceName);

    VkPhysicalDeviceFeatures feats;
    vkGetPhysicalDeviceFeatures(phys, &feats);
    printf("Features:\n");
    printf("  textureCompressionBC: %d\n", feats.textureCompressionBC);
    printf("  textureCompressionETC2: %d\n", feats.textureCompressionETC2);
    printf("  textureCompressionASTC_LDR: %d\n", feats.textureCompressionASTC_LDR);

    VkFormat bc_formats[] = {
        VK_FORMAT_BC1_RGB_UNORM_BLOCK,
        VK_FORMAT_BC1_RGBA_UNORM_BLOCK,
        VK_FORMAT_BC2_UNORM_BLOCK,
        VK_FORMAT_BC3_UNORM_BLOCK,
        VK_FORMAT_BC4_UNORM_BLOCK,
        VK_FORMAT_BC5_UNORM_BLOCK,
        VK_FORMAT_BC7_UNORM_BLOCK,
        VK_FORMAT_ASTC_4x4_UNORM_BLOCK,
        VK_FORMAT_ASTC_8x8_UNORM_BLOCK
    };
    const char *names[] = {
        "BC1_RGB", "BC1_RGBA", "BC2", "BC3", "BC4", "BC5", "BC7", "ASTC_4x4", "ASTC_8x8"
    };

    for (int i = 0; i < sizeof(bc_formats)/sizeof(bc_formats[0]); i++) {
        VkFormatProperties fp;
        vkGetPhysicalDeviceFormatProperties(phys, bc_formats[i], &fp);
        printf("Format %s: optimalFeatures = 0x%08x (SAMPLED=%d)\n",
               names[i], fp.optimalTilingFeatures,
               (fp.optimalTilingFeatures & VK_FORMAT_FEATURE_SAMPLED_IMAGE_BIT) != 0);
    }
    return 0;
}
