#include <stdint.h>
#include <stddef.h>

uint64_t nvn2_origin(const uint8_t *code) {
    (void)code;
    return 0;
}

int nvn2_lower(const uint8_t *control, const uint8_t *code, const uint8_t **out_control, const uint8_t **out_code) {
    (void)control;
    (void)code;
    if (out_control) *out_control = NULL;
    if (out_code) *out_code = NULL;
    return 0;
}
