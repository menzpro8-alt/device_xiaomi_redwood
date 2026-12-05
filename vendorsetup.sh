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
        "https://github.com/menzpro8-alt/vendor_xiaomi_redwood.git" "seventeen"
    _redwood_clone "vendor/xiaomi/redwood-miuicamera" \
        "https://github.com/suvojeet-sengupta/android_vendor_xiaomi_redwood-miuicamera.git" "miui-seventeen"

    # Assemble split MiuiCamera.apk immediately on first envsetup pass
    local miuicam_dir="$rom_root/vendor/xiaomi/redwood-miuicamera/vendor/proprietary/system/priv-app/MiuiCamera"
    if [ ! -f "$miuicam_dir/MiuiCamera.apk" ] && [ -f "$miuicam_dir/MiuiCamera.apk.part00" ]; then
        echo "[redwood] Assembling MiuiCamera.apk..."
        cat "$miuicam_dir"/MiuiCamera.apk.part* > "$miuicam_dir/MiuiCamera.apk"
    fi

    # Kernel sources, devicetrees, and modules (for local kernel builds)
    _redwood_clone "kernel/xiaomi/redwood-6.18-kernel" \
        "https://github.com/menzpro8-alt/redwood-6.18-kernel.git" "6.18.66"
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
        "https://github.com/suvojeet-sengupta/hardware_dolby.git" "moto/dolby-dolbyvision"
    if [ ! -d "$rom_root/packages/apps/LunarisDolby" ]; then
        echo "[redwood] Fetching LunarisDolby UI from ziti-resources/hardware_dolby (17)..."
        local tmp_lunaris
        tmp_lunaris="$(mktemp -d)"
        if git clone --depth=1 --filter=blob:none --sparse -b "17" \
            "https://github.com/ziti-resources/hardware_dolby.git" "$tmp_lunaris" && \
            git -C "$tmp_lunaris" sparse-checkout set "LunarisDolby" && \
            [ -d "$tmp_lunaris/LunarisDolby" ]; then
            mkdir -p "$rom_root/packages/apps"
            mv "$tmp_lunaris/LunarisDolby" "$rom_root/packages/apps/LunarisDolby"
        else
            echo "[redwood] WARNING: Failed to fetch LunarisDolby UI"
        fi
        rm -rf "$tmp_lunaris"
    fi
    _redwood_clone "hardware/redwood-compat" \
        "https://github.com/suvojeet-sengupta/android_hardware_redwood_compat.git" "seventeen"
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

    unset -f _redwood_clone
}

_redwood_vendorsetup
unset -f _redwood_vendorsetup
