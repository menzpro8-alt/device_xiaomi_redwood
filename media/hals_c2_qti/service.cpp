/*
 * Copyright (c) 2021 Qualcomm Technologies, Inc.
 * All Rights Reserved.
 * Confidential and Proprietary - Qualcomm Technologies, Inc.
 *
 * Copyright (c) 2012-2013, 2016-2020, The Linux Foundation. All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *     * Redistributions of source code must retain the above copyright
 *       notice, this list of conditions and the following disclaimer.
 *     * Redistributions in binary form must reproduce the above
 *       copyright notice, this list of conditions and the following
 *       disclaimer in the documentation and/or other materials provided
 *       with the distribution.
 *     * Neither the name of The Linux Foundation nor the names of its
 *       contributors may be used to endorse or promote products derived
 *       from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED "AS IS" AND ANY EXPRESS OR IMPLIED
 * WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NON-INFRINGEMENT
 * ARE DISCLAIMED.  IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS
 * BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR
 * BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE
 * OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN
 * IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

#define LOG_TAG "vendor.qti.media.c2@1.0-service"

#include <dlfcn.h>
#include <signal.h>
#include <string.h>

#include <memory>
#include <string>

#include <C2Component.h>
#include <android/hardware/media/c2/1.0/IComponentStore.h>
#include <binder/ProcessState.h>
#include <codec2/hidl/1.0/ComponentStore.h>
#include <hidl/HidlTransportSupport.h>
#include <log/log.h>
#include <minijail.h>

namespace {

constexpr const char* kBaseSeccompPolicyPath =
#ifdef __LP64__
    "/vendor/etc/seccomp_policy/codec2.vendor.base-arm64.policy";
#else
    "/vendor/etc/seccomp_policy/codec2.vendor.base-arm.policy";
#endif

constexpr const char* kExtSeccompPolicyPath =
#ifdef __LP64__
    "/vendor/etc/seccomp_policy/codec2.vendor.ext-arm64.policy";
#else
    "/vendor/etc/seccomp_policy/codec2.vendor.ext-arm.policy";
#endif

constexpr const char* kCoreLibName = "libqcodec2_core.so";
constexpr const char* kFactoryGetterSymbol = "QC2ComponentStoreFactoryGetter";

class QC2ComponentStoreFactory {
public:
    virtual ~QC2ComponentStoreFactory() = default;
    virtual std::shared_ptr<C2ComponentStore> getStore() = 0;
};

using QC2ComponentStoreFactoryGetter_t = QC2ComponentStoreFactory* (*)(int major, int minor);

}  // namespace

int main(int argc, char** argv) {
    signal(SIGPIPE, SIG_IGN);

#ifdef __LP64__
    ALOGD("media HW codec (64-bit) service starting...");
#else
    ALOGD("media HW codec (32-bit) service starting...");
#endif

    android::SetUpMinijail(kBaseSeccompPolicyPath, kExtSeccompPolicyPath);

    if (argc > 0 && argv != nullptr && argv[0] != nullptr) {
        strlcpy(argv[0], "media.hwcodec", strlen(argv[0]));
    }

    android::ProcessState::initWithDriver("/dev/vndbinder");
    android::ProcessState::self()->startThreadPool();
    android::hardware::configureRpcThreadpool(8, true);

    void* handle = dlopen(kCoreLibName, RTLD_LAZY);
    if (handle == nullptr) {
        ALOGE("QC2HALService: failed to open %s: %s", kCoreLibName, dlerror());
        return 0;
    }

    auto getter = reinterpret_cast<QC2ComponentStoreFactoryGetter_t>(
        dlsym(handle, kFactoryGetterSymbol));
    if (getter == nullptr) {
        ALOGE("QC2HALService: failed to load symbol %s: %s", kFactoryGetterSymbol, dlerror());
        dlclose(handle);
        return 0;
    }

    QC2ComponentStoreFactory* factory = getter(1, 0);
    if (factory == nullptr) {
        ALOGE("QC2HALService: failed to get Store factory !");
        dlclose(handle);
        return 0;
    }

    using android::hardware::media::c2::V1_0::IComponentStore;
    using android::hardware::media::c2::V1_0::utils::ComponentStore;

    android::sp<IComponentStore> service = new ComponentStore(factory->getStore());
    if (service == nullptr) {
        ALOGE("Cannot create Codec2's IComponentStore default service.");
        dlclose(handle);
        return 0;
    }

    if (service->registerAsService("default") != android::OK) {
        ALOGE("Cannot register Codec2's IComponentStore default service...");
        dlclose(handle);
        return 0;
    }

    ALOGI("Codec2's IComponentStore default service created.");
    android::hardware::joinRpcThreadpool();
    return 0;
}
