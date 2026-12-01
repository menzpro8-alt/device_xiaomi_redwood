#!/bin/bash
#
# vendorsetup.sh for device/xiaomi/redwood
# Auto-executed when running "source build/envsetup.sh"
#

_redwood_vendorsetup() {
    local script_dir rom_root
    script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
    rom_root="$(cd -- "$script_dir/../../.." && pwd -P)"

    _redwood_clone() {
        local rel_path="$1" repo_url="$2" branch="$3"
        local target="$rom_root/$rel_path"
        if [ ! -d "$target" ]; then
            echo "[redwood] Cloning $rel_path ($branch)..."
            mkdir -p "$(dirname "$target")"
            git clone --depth=1 -b "$branch" "$repo_url" "$target" || \
                echo "[redwood] WARNING: Failed to clone $rel_path from $repo_url"
        fi
    }

    # Kernel prebuilts
    _redwood_clone "device/xiaomi/redwood-kernel-6.18" \
        "https://github.com/menzpro8-alt/device_xiaomi_redwood-kernel-6.18.git" "main"

    # Vendor trees
    _redwood_clone "vendor/xiaomi/redwood" \
        "https://github.com/menzpro8-alt/vendor_xiaomi_redwood.git" "pinguin"
    _redwood_clone "vendor/xiaomi/redwood-miuicamera" \
        "https://github.com/menzpro8-alt/vendor_xiaomi_redwood-miuicamera.git" "seventeen"

    # Kernel sources, devicetrees, and modules (for local kernel builds)
    _redwood_clone "kernel/xiaomi/redwood-6.18-kernel" \
        "https://github.com/menzpro8-alt/redwood-6.18-kernel.git" "main"
    _redwood_clone "kernel/xiaomi/redwood-6.18-devicetrees" \
        "https://github.com/menzpro8-alt/redwood-6.18-devicetrees.git" "main"
    _redwood_clone "kernel/xiaomi/redwood-6.18-modules" \
        "https://github.com/menzpro8-alt/redwood-6.18-modules.git" "main"

    # Prevent Soong/Kati from scanning Qualcomm Android.bp/Android.mk in kernel/xiaomi
    if [ -d "$rom_root/kernel/xiaomi" ] && [ ! -f "$rom_root/kernel/xiaomi/.find-ignore" ]; then
        : > "$rom_root/kernel/xiaomi/.find-ignore"
    fi

    # Hardware & Audio/Music extras
    _redwood_clone "hardware/xiaomi" \
        "https://github.com/LineageOS/android_hardware_xiaomi.git" "lineage-24.0"
    _redwood_clone "hardware/dolby" \
        "https://github.com/ziti-resources/hardware_dolby.git" "17"
    _redwood_clone "hardware/google/pixel" \
        "https://github.com/LineageOS/android_hardware_google_pixel.git" "lineage-24.0"
    _redwood_clone "hardware/lineage/interfaces" \
        "https://github.com/LineageOS/android_hardware_lineage_interfaces.git" "lineage-24.0"
    _redwood_clone "device/lineage/sepolicy" \
        "https://github.com/LineageOS/android_device_lineage_sepolicy.git" "lineage-24.0"
    _redwood_clone "hardware/qcom-caf/sm8350/display" \
        "https://github.com/LineageOS/android_hardware_qcom_display.git" "lineage-24.0-caf-sm8350"
    _redwood_clone "hardware/qcom-caf/sm8350/audio" \
        "https://github.com/LineageOS/android_hardware_qcom_audio.git" "lineage-24.0-caf-sm8350"
    _redwood_clone "hardware/qcom-caf/common" \
        "https://github.com/LineageOS/android_hardware_qcom-caf_common.git" "lineage-24.0"
    rm -rf "$rom_root/hardware/qcom-caf/common/Android.bp" \
        "$rom_root/hardware/qcom-caf/common/memtrack" \
        "$rom_root/hardware/qcom-caf/common/fwk-detect"
    _redwood_clone "vendor/qcom/opensource/display" \
        "https://github.com/LineageOS/android_vendor_qcom_opensource_display.git" "lineage-24.0"
    _redwood_clone "external/tinyxml" \
        "https://github.com/LineageOS/android_external_tinyxml.git" "staging/cm-14.0"
    rm -f "$rom_root/external/tinyxml/Android.mk"
    if [ -d "$rom_root/external/tinyxml" ] && [ ! -f "$rom_root/external/tinyxml/Android.bp" ]; then
        cat << 'EOF' > "$rom_root/external/tinyxml/Android.bp"
cc_library_shared {
    name: "libtinyxml",
    vendor_available: true,
    srcs: [
        "tinystr.cpp",
        "tinyxml.cpp",
        "tinyxmlerror.cpp",
        "tinyxmlparser.cpp",
    ],
    cflags: [
        "-DTIXML_USE_STL",
        "-Wno-error",
        "-Wno-undefined-bool-conversion",
        "-Wno-logical-op-parentheses",
    ],
    export_cflags: ["-Wno-undefined-bool-conversion"],
    export_include_dirs: ["."],
}
EOF
    fi
    if [ -f "$rom_root/vendor/qcom/opensource/display/Android.bp" ]; then
        printf "soong_namespace {\n}\n" > "$rom_root/vendor/qcom/opensource/display/Android.bp"
    fi
    _redwood_clone "packages/apps/AxionFx" \
        "https://github.com/menzpro8-alt/android_packages_apps_AxionFx.git" "lineage-24.0"
    _redwood_clone "external/steam-audio" \
        "https://github.com/AxionAOSP/android_external_steam-audio.git" "lineage-24.0"

    # Allow AxionFx and steam-audio to use libpffft
    if [ -f "$rom_root/external/pffft/Android.bp" ] && ! grep -q "//external/steam-audio" "$rom_root/external/pffft/Android.bp"; then
        sed -i '/"\/\/external\/webrtc:__subpackages__",/i \        "//external/steam-audio",\n        "//packages/apps/AxionFx:__subpackages__",' "$rom_root/external/pffft/Android.bp"
    fi
    _redwood_clone "packages/apps/ArchiveTune" \
        "https://github.com/menzpro8-alt/packages_apps_ArchiveTune.git" "main"

    # Ensure sm8350 CAF namespace exists for display/audio HALs
    if [ -d "$rom_root/hardware/qcom-caf/sm8350" ] && [ ! -f "$rom_root/hardware/qcom-caf/sm8350/Android.bp" ]; then
        cat << 'EOF' > "$rom_root/hardware/qcom-caf/sm8350/Android.bp"
soong_namespace {
    imports: [
        "vendor/qcom/opensource/display",
    ],
}
EOF
    fi

    # Provide generated_kernel_headers and qti_kernel_headers
    if [ -d "$rom_root/device/xiaomi/redwood-kernel-6.18/kernel-headers" ] && [ ! -f "$rom_root/device/xiaomi/redwood-kernel-6.18/Android.bp" ]; then
        cat << 'EOF' > "$rom_root/device/xiaomi/redwood-kernel-6.18/Android.bp"
cc_library_headers {
    name: "generated_kernel_headers",
    export_include_dirs: [
        "kernel-headers",
        "kernel-headers/audio",
    ],
    vendor_available: true,
    recovery_available: true,
}

cc_library_headers {
    name: "qti_kernel_headers",
    export_include_dirs: [
        "kernel-headers",
        "kernel-headers/audio",
    ],
    vendor_available: true,
    recovery_available: true,
}
EOF
    fi

    unset -f _redwood_clone
}

_redwood_vendorsetup
unset -f _redwood_vendorsetup
