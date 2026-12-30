use jni::JNIEnv;
use jni::objects::JClass;
use jni::sys::{jint, jstring};
use std::fs;
use std::path::Path;

fn read_mem_mb() -> (u64, u64) {
    let mut total_mb = 0u64;
    let mut avail_mb = 0u64;

    if let Ok(meminfo) = fs::read_to_string("/proc/meminfo") {
        for line in meminfo.lines() {
            if line.starts_with("MemTotal:") {
                if let Some(kb) = line.split_whitespace().nth(1).and_then(|v| v.parse::<u64>().ok()) {
                    total_mb = kb / 1024;
                }
            } else if line.starts_with("MemAvailable:") {
                if let Some(kb) = line.split_whitespace().nth(1).and_then(|v| v.parse::<u64>().ok()) {
                    avail_mb = kb / 1024;
                }
            }
        }
    }
    (avail_mb, total_mb)
}

#[no_mangle]
pub extern "system" fn Java_com_mcrustlauncher_NativeCore_getHardwareReport(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let vulkan_ready = Path::new("/system/lib64/libvulkan.so").exists()
        || Path::new("/vendor/lib64/libvulkan.so").exists();

    let (avail_mb, total_mb) = read_mem_mb();

    let report = format!(
        "Rust Core: ACTIVE\nVulkan Driver: {}\nRAM: {} MB Free / {} MB Total",
        if vulkan_ready { "SUPPORTED (Native)" } else { "NOT FOUND" },
        avail_mb,
        total_mb
    );

    env.new_string(report)
        .expect("Couldn't create java string!")
        .into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_mcrustlauncher_NativeCore_getSafeXmxMb(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    let (avail_mb, _) = read_mem_mb();
    let safe = (avail_mb * 65) / 100;
    safe.clamp(512, 1536) as jint
}
