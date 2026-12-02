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

# Maintainer Name
INFINITY_MAINTAINER := Hamid
# Whether the device supports Fingerprint On Display
TARGET_HAS_UDFPS := false

# Whether Including Google Apps
WITH_GAPPS := true

# Audio & Dolby flags (set before inheriting device.mk and vendor/lineage/config/common.mk)
TARGET_INCLUDES_OEM_App := false
TARGET_INCLUDES_DolbyVision := true

# Inherit from redwood device
$(call inherit-product, device/xiaomi/redwood/device.mk)

# Inherit some common Infinity stuff.
$(call inherit-product, vendor/infinity/config/common_full_phone.mk)

PRODUCT_BRAND := POCO
PRODUCT_DEVICE := redwood
PRODUCT_MANUFACTURER := Xiaomi
PRODUCT_MODEL := 22101320G
PRODUCT_NAME := infinity_redwood

PRODUCT_GMS_CLIENTID_BASE := android-xiaomi

PRODUCT_SYSTEM_NAME := redwood_global
PRODUCT_SYSTEM_DEVICE := redwood

PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc=self \
    BuildFingerprint=self \
    DeviceName=$(PRODUCT_SYSTEM_DEVICE) \
    DeviceProduct=$(PRODUCT_SYSTEM_NAME)

# Replace Google Messages / Contacts / Files / Photos / Phone with the
# lightweight non-GApps apps (Messaging, Contacts, DocumentsUI, Glimpse, Dialer)
PRODUCT_PACKAGES += \
    Contacts \
    Dialer \
    DocumentsUI \
    Glimpse \
    messaging
