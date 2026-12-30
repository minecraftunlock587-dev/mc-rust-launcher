use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use std::ffi::{CStr, CString};
use std::fs;
use std::os::raw::{c_char, c_int, c_void};
use std::path::Path;

extern "C" {
    fn dlopen(filename: *const c_char, flag: c_int) -> *mut c_void;
    fn dlsym(handle: *mut c_void, symbol: *const c_char) -> *mut c_void;
    fn dlerror() -> *const c_char;
}

const RTLD_LAZY: c_int = 1;
const JNI_VERSION_1_8: c_int = 0x00010008;

#[repr(C)]
struct JavaVMOption {
    option_string: *mut c_char,
    extra_info: *mut c_void,
}

#[repr(C)]
struct JavaVMInitArgs {
    version: c_int,
    n_options: c_int,
    options: *mut JavaVMOption,
    ignore_unrecognized: u8,
}

type CreateJavaVMFn =
    unsafe extern "C" fn(*mut *mut c_void, *mut *mut c_void, *mut c_void) -> c_int;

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

#[no_mangle]
pub extern "system" fn Java_com_mcrustlauncher_NativeCore_bootJvm(
    mut env: JNIEnv,
    _class: JClass,
    libjvm_path: JString,
    classpath: JString,
    xmx_mb: jint,
) -> jstring {
    let jvm_path_str: String = match env.get_string(&libjvm_path) {
        Ok(s) => s.into(),
        Err(e) => return env.new_string(format!("Path error: {}", e)).unwrap().into_raw(),
    };
    let cp_str: String = match env.get_string(&classpath) {
        Ok(s) => s.into(),
        Err(e) => return env.new_string(format!("Classpath error: {}", e)).unwrap().into_raw(),
    };

    let c_path = CString::new(jvm_path_str.clone()).unwrap();
    let result_msg = unsafe {
        let handle = dlopen(c_path.as_ptr(), RTLD_LAZY);
        if handle.is_null() {
            let err_ptr = dlerror();
            let err = if !err_ptr.is_null() {
                CStr::from_ptr(err_ptr).to_string_lossy().into_owned()
            } else {
                "Unknown dlopen error".to_string()
            };
            format!("ERROR loading libjvm.so: {}", err)
        } else {
            let sym_name = CString::new("JNI_CreateJavaVM").unwrap();
            let sym = dlsym(handle, sym_name.as_ptr());
            if sym.is_null() {
                "ERROR: JNI_CreateJavaVM symbol not found in libjvm.so".to_string()
            } else {
                let create_vm: CreateJavaVMFn = std::mem::transmute(sym);
                let opt_xmx = CString::new(format!("-Xmx{}m", xmx_mb)).unwrap();
                let opt_xms = CString::new("-Xms256m").unwrap();
                let opt_cp = CString::new(format!("-Djava.class.path={}", cp_str)).unwrap();
                let opt_headless = CString::new("-Djava.awt.headless=true").unwrap();

                let mut options = [
                    JavaVMOption { option_string: opt_xmx.as_ptr() as *mut c_char, extra_info: std::ptr::null_mut() },
                    JavaVMOption { option_string: opt_xms.as_ptr() as *mut c_char, extra_info: std::ptr::null_mut() },
                    JavaVMOption { option_string: opt_cp.as_ptr() as *mut c_char, extra_info: std::ptr::null_mut() },
                    JavaVMOption { option_string: opt_headless.as_ptr() as *mut c_char, extra_info: std::ptr::null_mut() },
                ];

                let mut args = JavaVMInitArgs {
                    version: JNI_VERSION_1_8,
                    n_options: options.len() as c_int,
                    options: options.as_mut_ptr(),
                    ignore_unrecognized: 1,
                };

                let mut vm: *mut c_void = std::ptr::null_mut();
                let mut jvm_env: *mut c_void = std::ptr::null_mut();

                let res = create_vm(&mut vm, &mut jvm_env, &mut args as *mut _ as *mut c_void);
                if res == 0 && !vm.is_null() {
                    format!("JVM_OK: Java 21 VM booted with -Xmx{}m! Ready for Fabric KnotClient.", xmx_mb)
                } else {
                    format!("JVM_FAIL: JNI_CreateJavaVM returned code {}", res)
                }
            }
        }
    };

    env.new_string(result_msg).unwrap().into_raw()
}
