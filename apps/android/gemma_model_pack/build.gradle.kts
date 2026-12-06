plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("gemma_model_pack")
    dynamicDelivery {
        // "install-time" bundles the model offline at initial install (AAB limit <= 1 GB for install-time packs;
        // gemma3-1b-it-int4.litertlm is ~529 MB, so it fits cleanly under 1 GB).
        // Switch to "on-demand" if shipping multiple variants or keeping initial install lightweight.
        deliveryType.set("install-time")
    }
}
