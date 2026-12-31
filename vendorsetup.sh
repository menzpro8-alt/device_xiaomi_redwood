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
        "https://github.com/menzpro8-alt/vendor_xiaomi_redwood.git" "64-only"
    _redwood_clone "vendor/xiaomi/redwood-miuicamera" \
        "https://github.com/suvojeet-sengupta/android_vendor_xiaomi_redwood-miuicamera.git" "miui-seventeen"
    _redwood_clone "vendor/mivendor/holi" \
        "https://github.com/menzpro8-alt/android_vendor_xiaomi_mivendor.git" "64-only"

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
        "https://github.com/Fucking-Projekt/hardware_dolby.git" "sony-A17"
    _redwood_clone "packages/apps/DolbyUI" \
        "https://github.com/Fucking-Projekt/packages_apps_DolbyUI.git" "16.0"
    _redwood_clone "hardware/redwood-compat" \
        "https://github.com/suvojeet-sengupta/android_hardware_redwood_compat.git" "seventeen"
    _redwood_clone "packages/apps/AxionFx" \
        "https://github.com/menzpro8-alt/android_packages_apps_AxionFx.git" "64-only"
    _redwood_clone "external/steam-audio" \
        "https://github.com/AxionAOSP/android_external_steam-audio.git" "lineage-24.0"

    # Allow AxionFx and steam-audio to use libpffft
    if [ -f "$rom_root/external/pffft/Android.bp" ] && ! grep -q "//external/steam-audio" "$rom_root/external/pffft/Android.bp"; then
        sed -i '/"\/\/external\/webrtc:__subpackages__",/i \        "//external/steam-audio",\n        "//packages/apps/AxionFx:__subpackages__",' "$rom_root/external/pffft/Android.bp"
    fi

    # Fix libcodec2_hidl_shim.vendor for hardware/dolby
    if [ -f "$rom_root/hardware/redwood-compat/Android.bp" ] && grep -q "vendor: true," "$rom_root/hardware/redwood-compat/Android.bp"; then
        sed -i 's/vendor: true,/vendor_available: true,/' "$rom_root/hardware/redwood-compat/Android.bp"
    fi

    # Enable Rust backend on android.hardware.biometrics.face for mivendor FaceHAL
    if [ -f "$rom_root/hardware/interfaces/biometrics/face/aidl/Android.bp" ] && ! grep -q "libnativewindow_rs" "$rom_root/hardware/interfaces/biometrics/face/aidl/Android.bp"; then
        python3 -c '
p = "'"$rom_root"'/hardware/interfaces/biometrics/face/aidl/Android.bp"
txt = open(p).read()
old = "        rust: {\n            enabled: false,\n        },"
new = "        rust: {\n            enabled: true,\n            additional_rustlibs: [\n                \"libnativewindow_rs\",\n            ],\n        },"
if old in txt:
    open(p, "w").write(txt.replace(old, new, 1))
'
    fi

    # Fix LunarisDolby ExposedDropdownMenu / menuAnchor for Material3 1.5+
    local dolby_eq="$rom_root/packages/apps/DolbyUI/LunarisDolby/src/org/lunaris/dolby/ui/screens/ModernEqualizerScreen.kt"
    if [ -f "$dolby_eq" ] && ! grep -q "ExposedDropdownMenuAnchorType" "$dolby_eq"; then
        sed -i '/import androidx.compose.material3.ExposedDropdownMenuBox/i import androidx.compose.material3.ExposedDropdownMenu\nimport androidx.compose.material3.ExposedDropdownMenuAnchorType' "$dolby_eq"
        sed -i 's/\.menuAnchor()/\.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)/' "$dolby_eq"
    fi

    # Fix missing C++23 standard headers in hardware/xiaomi
    local x_sess="$rom_root/hardware/xiaomi/aidl/fingerprint/Session.cpp"
    if [ -f "$x_sess" ] && ! grep -q "#include <functional>" "$x_sess"; then
        sed -i '/#include <thread>/i #include <functional>' "$x_sess"
    fi
    local x_fp="$rom_root/hardware/xiaomi/aidl/fingerprint/Fingerprint.cpp"
    if [ -f "$x_fp" ] && ! grep -q "#include <algorithm>" "$x_fp"; then
        sed -i '/#include "Fingerprint.h"/a \n#include <algorithm>' "$x_fp"
    fi
    local x_sens="$rom_root/hardware/xiaomi/aidl/sensors/HalProxy.cpp"
    if [ -f "$x_sens" ] && ! grep -q "#include <mutex>" "$x_sens"; then
        sed -i '/#include <cinttypes>/i #include <algorithm>' "$x_sens"
        sed -i '/#include <thread>/i #include <mutex>' "$x_sens"
    fi

    # Fix duplicate symbol dbg_trace_max_lab_reads in st-hal
    local st_h="$rom_root/vendor/qcom/opensource/audio-hal/st-hal/sound_trigger_hw.h"
    local st_c="$rom_root/vendor/qcom/opensource/audio-hal/st-hal/sound_trigger_hw.c"
    if [ -f "$st_h" ] && grep -q "^int dbg_trace_max_lab_reads;" "$st_h"; then
        python3 -c '
h = "'"$st_h"'"
txt = open(h).read()
old = "#ifdef LINUX_ENABLED\nextern int dbg_trace_max_lab_reads;\n#else\nint dbg_trace_max_lab_reads;\n#endif"
if old in txt:
    open(h, "w").write(txt.replace(old, "extern int dbg_trace_max_lab_reads;", 1))
'
    fi
    if [ -f "$st_c" ] && ! grep -q "int dbg_trace_max_lab_reads" "$st_c"; then
        sed -i '/static unsigned int stdev_ref_cnt = 0;/i int dbg_trace_max_lab_reads = 0;' "$st_c"
    fi

    # Drop GoogleContacts, GoogleDialer, and DocumentsUIGoogle from gms_pico.mk
    # so AOSP Contacts, Dialer, and DocumentsUI (Files) are installed instead
    local gms_pico="$rom_root/vendor/gms/gms_pico.mk"
    if [ -f "$gms_pico" ]; then
        sed -i '/^[[:space:]]*GoogleContacts[[:space:]]*\\$/d; /^[[:space:]]*GoogleDialer[[:space:]]*\\$/d; /^[[:space:]]*DocumentsUIGoogle[[:space:]]*\\$/d' "$gms_pico"
    fi

    # Fix MiuiCamera getANativeWindow() crash on Android 17 QPR2:
    # Surface::connect(int, sp<IProducerListener>, bool) shifted vtable slot and
    # changed listener type to SurfaceListener; redirect to Surface::connect(int) (+0xb8)
    local miui_lib_dir="$rom_root/vendor/xiaomi/redwood-miuicamera/vendor/proprietary/system/lib64"
    if [ -d "$miui_lib_dir" ]; then
        python3 -c '
import pathlib
d = pathlib.Path("'"$miui_lib_dir"'")
for name, old_hex in [
    ("libcamera_algoup_jni.xiaomi.so", "41008052e3031f2a08a940f900013fd6"),
    ("libcamera_mianode_jni.xiaomi.so", "41008052e3031f2a08ad40f900013fd6"),
]:
    p = d / name
    if p.is_file():
        data = p.read_bytes()
        old = bytes.fromhex(old_hex)
        new = bytes.fromhex("41008052e3031f2a085d40f900013fd6")
        if old in data:
            p.write_bytes(data.replace(old, new, 1))
'
    fi

    unset -f _redwood_clone
}

_redwood_vendorsetup
unset -f _redwood_vendorsetup
