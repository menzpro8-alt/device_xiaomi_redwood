#
# Copyright (C) 2025 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# userdebug builds are for chasing bugs: keep them debuggable, with root ADB
# and no ADB authorization, so a boot that never finishes can still be read
# with adb logcat. Lineage turns debugging off in userdebug otherwise.
ifeq ($(TARGET_BUILD_VARIANT),userdebug)
WITH_ADB_INSECURE := true
endif

WITH_GMS := true
ZEROONE_MAINTAINER := Hamid
TARGET_PROVIDES_FACE_UNLOCK_HAL := true
TARGET_SUPPORTS_BLUR := true
TARGET_SUPPORTS_QUICK_TAP := true
TARGET_BLOCK_PLAY_GCAM := true
TARGET_HAS_UDFPS := false

# Audio & Dolby flags (set before inheriting device.mk and vendor/lineage/config/common.mk)
TARGET_INCLUDES_OEM_App := false
TARGET_INCLUDES_DolbyVision := true

# Inherit from redwood device
$(call inherit-product, device/xiaomi/redwood/device.mk)

$(call inherit-product, vendor/lineage/config/common_full_phone.mk)
$(call inherit-product-if-exists, vendor/lineage-priv/keys/keys.mk)

PRODUCT_BRAND := POCO
PRODUCT_DEVICE := redwood
PRODUCT_MANUFACTURER := Xiaomi
PRODUCT_MODEL := 22101320G
PRODUCT_NAME := lineage_redwood

PRODUCT_GMS_CLIENTID_BASE := android-xiaomi

PRODUCT_SYSTEM_NAME := redwood_global
PRODUCT_SYSTEM_DEVICE := redwood

PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc="redwood_global-user 14 UKQ1.231003.002 V816.0.10.0.UMSMIXM release-keys" \
    BuildFingerprint=POCO/redwood_global/redwood:14/UKQ1.231003.002/V816.0.10.0.UMSMIXM:user/release-keys \
    DeviceName=$(PRODUCT_SYSTEM_DEVICE) \
    DeviceProduct=$(PRODUCT_SYSTEM_NAME)

PRODUCT_PACKAGES += \
    Contacts \
    DeskClock \
    Dialer \
    DocumentsUI \
    Etar \
    ExactCalculator \
    Glimpse \
    Jelly \
    LatinIME \
    Launcher3QuickStep \
    messaging \
    Recorder \
    RedwoodRemoveDocumentsUIGoogle \
    RedwoodRemoveUpdater \
    Twelve
