#ifdef __ANDROID__
#include <vulkan/vulkan.h>
#include <stddef.h>

extern VkDevice vk_android_device(void);

#define LOAD_DEV_PROC(name) \
    static PFN_##name pfn_##name = NULL; \
    if (!pfn_##name) { \
        VkDevice dev = vk_android_device(); \
        if (dev) { \
            pfn_##name = (PFN_##name)vkGetDeviceProcAddr(dev, #name); \
            if (!pfn_##name) { \
                pfn_##name = (PFN_##name)vkGetDeviceProcAddr(dev, #name "KHR"); \
                if (!pfn_##name) { \
                    pfn_##name = (PFN_##name)vkGetDeviceProcAddr(dev, #name "EXT"); \
                } \
            } \
        } \
    }

VKAPI_ATTR void VKAPI_CALL vkCmdBeginRendering(VkCommandBuffer commandBuffer, const VkRenderingInfo* pRenderingInfo) {
    LOAD_DEV_PROC(vkCmdBeginRendering);
    if (pfn_vkCmdBeginRendering) pfn_vkCmdBeginRendering(commandBuffer, pRenderingInfo);
}

VKAPI_ATTR void VKAPI_CALL vkCmdEndRendering(VkCommandBuffer commandBuffer) {
    LOAD_DEV_PROC(vkCmdEndRendering);
    if (pfn_vkCmdEndRendering) pfn_vkCmdEndRendering(commandBuffer);
}

VKAPI_ATTR void VKAPI_CALL vkCmdPipelineBarrier2(VkCommandBuffer commandBuffer, const VkDependencyInfo* pDependencyInfo) {
    LOAD_DEV_PROC(vkCmdPipelineBarrier2);
    if (pfn_vkCmdPipelineBarrier2) pfn_vkCmdPipelineBarrier2(commandBuffer, pDependencyInfo);
}

VKAPI_ATTR void VKAPI_CALL vkCmdWriteTimestamp2(VkCommandBuffer commandBuffer, VkPipelineStageFlags2 stage, VkQueryPool queryPool, uint32_t query) {
    LOAD_DEV_PROC(vkCmdWriteTimestamp2);
    if (pfn_vkCmdWriteTimestamp2) pfn_vkCmdWriteTimestamp2(commandBuffer, stage, queryPool, query);
}

VKAPI_ATTR VkResult VKAPI_CALL vkQueueSubmit2(VkQueue queue, uint32_t submitCount, const VkSubmitInfo2* pSubmits, VkFence fence) {
    LOAD_DEV_PROC(vkQueueSubmit2);
    return pfn_vkQueueSubmit2 ? pfn_vkQueueSubmit2(queue, submitCount, pSubmits, fence) : VK_ERROR_INITIALIZATION_FAILED;
}

VKAPI_ATTR VkResult VKAPI_CALL vkGetSemaphoreCounterValue(VkDevice device, VkSemaphore semaphore, uint64_t* pValue) {
    LOAD_DEV_PROC(vkGetSemaphoreCounterValue);
    return pfn_vkGetSemaphoreCounterValue ? pfn_vkGetSemaphoreCounterValue(device, semaphore, pValue) : VK_ERROR_INITIALIZATION_FAILED;
}

VKAPI_ATTR VkResult VKAPI_CALL vkSignalSemaphore(VkDevice device, const VkSemaphoreSignalInfo* pSignalInfo) {
    LOAD_DEV_PROC(vkSignalSemaphore);
    return pfn_vkSignalSemaphore ? pfn_vkSignalSemaphore(device, pSignalInfo) : VK_ERROR_INITIALIZATION_FAILED;
}

VKAPI_ATTR VkResult VKAPI_CALL vkWaitSemaphores(VkDevice device, const VkSemaphoreWaitInfo* pWaitInfo, uint64_t timeout) {
    LOAD_DEV_PROC(vkWaitSemaphores);
    return pfn_vkWaitSemaphores ? pfn_vkWaitSemaphores(device, pWaitInfo, timeout) : VK_ERROR_INITIALIZATION_FAILED;
}

VKAPI_ATTR void VKAPI_CALL vkResetQueryPool(VkDevice device, VkQueryPool queryPool, uint32_t firstQuery, uint32_t queryCount) {
    LOAD_DEV_PROC(vkResetQueryPool);
    if (pfn_vkResetQueryPool) pfn_vkResetQueryPool(device, queryPool, firstQuery, queryCount);
}

// Extended Dynamic State 1, 2 & 3
VKAPI_ATTR void VKAPI_CALL vkCmdSetCullMode(VkCommandBuffer commandBuffer, VkCullModeFlags cullMode) {
    LOAD_DEV_PROC(vkCmdSetCullMode);
    if (pfn_vkCmdSetCullMode) pfn_vkCmdSetCullMode(commandBuffer, cullMode);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetFrontFace(VkCommandBuffer commandBuffer, VkFrontFace frontFace) {
    LOAD_DEV_PROC(vkCmdSetFrontFace);
    if (pfn_vkCmdSetFrontFace) pfn_vkCmdSetFrontFace(commandBuffer, frontFace);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetPrimitiveTopology(VkCommandBuffer commandBuffer, VkPrimitiveTopology primitiveTopology) {
    LOAD_DEV_PROC(vkCmdSetPrimitiveTopology);
    if (pfn_vkCmdSetPrimitiveTopology) pfn_vkCmdSetPrimitiveTopology(commandBuffer, primitiveTopology);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetViewportWithCount(VkCommandBuffer commandBuffer, uint32_t viewportCount, const VkViewport* pViewports) {
    LOAD_DEV_PROC(vkCmdSetViewportWithCount);
    if (pfn_vkCmdSetViewportWithCount) pfn_vkCmdSetViewportWithCount(commandBuffer, viewportCount, pViewports);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetScissorWithCount(VkCommandBuffer commandBuffer, uint32_t scissorCount, const VkRect2D* pScissors) {
    LOAD_DEV_PROC(vkCmdSetScissorWithCount);
    if (pfn_vkCmdSetScissorWithCount) pfn_vkCmdSetScissorWithCount(commandBuffer, scissorCount, pScissors);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthTestEnable(VkCommandBuffer commandBuffer, VkBool32 depthTestEnable) {
    LOAD_DEV_PROC(vkCmdSetDepthTestEnable);
    if (pfn_vkCmdSetDepthTestEnable) pfn_vkCmdSetDepthTestEnable(commandBuffer, depthTestEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthWriteEnable(VkCommandBuffer commandBuffer, VkBool32 depthWriteEnable) {
    LOAD_DEV_PROC(vkCmdSetDepthWriteEnable);
    if (pfn_vkCmdSetDepthWriteEnable) pfn_vkCmdSetDepthWriteEnable(commandBuffer, depthWriteEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthCompareOp(VkCommandBuffer commandBuffer, VkCompareOp depthCompareOp) {
    LOAD_DEV_PROC(vkCmdSetDepthCompareOp);
    if (pfn_vkCmdSetDepthCompareOp) pfn_vkCmdSetDepthCompareOp(commandBuffer, depthCompareOp);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthBiasEnable(VkCommandBuffer commandBuffer, VkBool32 depthBiasEnable) {
    LOAD_DEV_PROC(vkCmdSetDepthBiasEnable);
    if (pfn_vkCmdSetDepthBiasEnable) pfn_vkCmdSetDepthBiasEnable(commandBuffer, depthBiasEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetStencilTestEnable(VkCommandBuffer commandBuffer, VkBool32 stencilTestEnable) {
    LOAD_DEV_PROC(vkCmdSetStencilTestEnable);
    if (pfn_vkCmdSetStencilTestEnable) pfn_vkCmdSetStencilTestEnable(commandBuffer, stencilTestEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetStencilOp(VkCommandBuffer commandBuffer, VkStencilFaceFlags faceMask, VkStencilOp failOp, VkStencilOp passOp, VkStencilOp depthFailOp, VkCompareOp compareOp) {
    LOAD_DEV_PROC(vkCmdSetStencilOp);
    if (pfn_vkCmdSetStencilOp) pfn_vkCmdSetStencilOp(commandBuffer, faceMask, failOp, passOp, depthFailOp, compareOp);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetRasterizerDiscardEnable(VkCommandBuffer commandBuffer, VkBool32 rasterizerDiscardEnable) {
    LOAD_DEV_PROC(vkCmdSetRasterizerDiscardEnable);
    if (pfn_vkCmdSetRasterizerDiscardEnable) pfn_vkCmdSetRasterizerDiscardEnable(commandBuffer, rasterizerDiscardEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetPrimitiveRestartEnable(VkCommandBuffer commandBuffer, VkBool32 primitiveRestartEnable) {
    LOAD_DEV_PROC(vkCmdSetPrimitiveRestartEnable);
    if (pfn_vkCmdSetPrimitiveRestartEnable) pfn_vkCmdSetPrimitiveRestartEnable(commandBuffer, primitiveRestartEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetVertexInputEXT(VkCommandBuffer commandBuffer, uint32_t vertexBindingDescriptionCount, const VkVertexInputBindingDescription2EXT* pVertexBindingDescriptions, uint32_t vertexAttributeDescriptionCount, const VkVertexInputAttributeDescription2EXT* pVertexAttributeDescriptions) {
    LOAD_DEV_PROC(vkCmdSetVertexInputEXT);
    if (pfn_vkCmdSetVertexInputEXT) pfn_vkCmdSetVertexInputEXT(commandBuffer, vertexBindingDescriptionCount, pVertexBindingDescriptions, vertexAttributeDescriptionCount, pVertexAttributeDescriptions);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetColorBlendEnableEXT(VkCommandBuffer commandBuffer, uint32_t firstAttachment, uint32_t attachmentCount, const VkBool32* pColorBlendEnables) {
    LOAD_DEV_PROC(vkCmdSetColorBlendEnableEXT);
    if (pfn_vkCmdSetColorBlendEnableEXT) pfn_vkCmdSetColorBlendEnableEXT(commandBuffer, firstAttachment, attachmentCount, pColorBlendEnables);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetColorBlendEquationEXT(VkCommandBuffer commandBuffer, uint32_t firstAttachment, uint32_t attachmentCount, const VkColorBlendEquationEXT* pColorBlendEquations) {
    LOAD_DEV_PROC(vkCmdSetColorBlendEquationEXT);
    if (pfn_vkCmdSetColorBlendEquationEXT) pfn_vkCmdSetColorBlendEquationEXT(commandBuffer, firstAttachment, attachmentCount, pColorBlendEquations);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetColorWriteMaskEXT(VkCommandBuffer commandBuffer, uint32_t firstAttachment, uint32_t attachmentCount, const VkColorComponentFlags* pColorWriteMasks) {
    LOAD_DEV_PROC(vkCmdSetColorWriteMaskEXT);
    if (pfn_vkCmdSetColorWriteMaskEXT) pfn_vkCmdSetColorWriteMaskEXT(commandBuffer, firstAttachment, attachmentCount, pColorWriteMasks);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetPolygonModeEXT(VkCommandBuffer commandBuffer, VkPolygonMode polygonMode) {
    LOAD_DEV_PROC(vkCmdSetPolygonModeEXT);
    if (pfn_vkCmdSetPolygonModeEXT) pfn_vkCmdSetPolygonModeEXT(commandBuffer, polygonMode);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetAlphaToCoverageEnableEXT(VkCommandBuffer commandBuffer, VkBool32 alphaToCoverageEnable) {
    LOAD_DEV_PROC(vkCmdSetAlphaToCoverageEnableEXT);
    if (pfn_vkCmdSetAlphaToCoverageEnableEXT) pfn_vkCmdSetAlphaToCoverageEnableEXT(commandBuffer, alphaToCoverageEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdSetDepthClampEnableEXT(VkCommandBuffer commandBuffer, VkBool32 depthClampEnable) {
    LOAD_DEV_PROC(vkCmdSetDepthClampEnableEXT);
    if (pfn_vkCmdSetDepthClampEnableEXT) pfn_vkCmdSetDepthClampEnableEXT(commandBuffer, depthClampEnable);
}

VKAPI_ATTR void VKAPI_CALL vkCmdBindVertexBuffers2(VkCommandBuffer commandBuffer, uint32_t firstBinding, uint32_t bindingCount, const VkBuffer* pBuffers, const VkDeviceSize* pOffsets, const VkDeviceSize* pSizes, const VkDeviceSize* pStrides) {
    LOAD_DEV_PROC(vkCmdBindVertexBuffers2);
    if (pfn_vkCmdBindVertexBuffers2) pfn_vkCmdBindVertexBuffers2(commandBuffer, firstBinding, bindingCount, pBuffers, pOffsets, pSizes, pStrides);
}

#endif

VKAPI_ATTR void VKAPI_CALL vkGetDeviceImageMemoryRequirements(VkDevice device, const VkDeviceImageMemoryRequirements* pInfo, VkMemoryRequirements2* pMemoryRequirements) {
    LOAD_DEV_PROC(vkGetDeviceImageMemoryRequirements);
    if (pfn_vkGetDeviceImageMemoryRequirements) pfn_vkGetDeviceImageMemoryRequirements(device, pInfo, pMemoryRequirements);
}

VKAPI_ATTR void VKAPI_CALL vkGetDeviceBufferMemoryRequirements(VkDevice device, const VkDeviceBufferMemoryRequirements* pInfo, VkMemoryRequirements2* pMemoryRequirements) {
    LOAD_DEV_PROC(vkGetDeviceBufferMemoryRequirements);
    if (pfn_vkGetDeviceBufferMemoryRequirements) pfn_vkGetDeviceBufferMemoryRequirements(device, pInfo, pMemoryRequirements);
}
