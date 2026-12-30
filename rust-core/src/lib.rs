use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use std::env;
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
const RTLD_GLOBAL: c_int = 256;

type JliLaunchFn = unsafe extern "C" fn(
    argc: c_int,
    argv: *const *const c_char,
    jargc: c_int,
    jargv: *const *const c_char,
    appclassc: c_int,
    appclassv: *const *const c_char,
    fullversion: *const c_char,
    dotversion: *const c_char,
    pname: *const c_char,
    lname: *const c_char,
    javaargs: u8,
    cpwildcard: u8,
    javaw: u8,
    ergo: c_int,
) -> c_int;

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
    jre_home: JString,
    classpath: JString,
    xmx_mb: jint,
) -> jstring {
    let jre_str: String = match env.get_string(&jre_home) {
        Ok(s) => s.into(),
        Err(e) => return env.new_string(format!("Path error: {}", e)).unwrap().into_raw(),
    };
    let cp_str: String = match env.get_string(&classpath) {
        Ok(s) => s.into(),
        Err(e) => return env.new_string(format!("Classpath error: {}", e)).unwrap().into_raw(),
    };

    // Set JAVA_HOME and LD_LIBRARY_PATH for OpenJDK 21
    let lib_dir = format!("{}/lib", jre_str);
    let server_dir = format!("{}/lib/server", jre_str);
    let ld_path = format!("{}:{}:/system/lib64:/vendor/lib64", server_dir, lib_dir);
    env::set_var("JAVA_HOME", &jre_str);
    env::set_var("LD_LIBRARY_PATH", &ld_path);

    let jli_candidates = [
        format!("{}/lib/libjli.so", jre_str),
        format!("{}/lib/jli/libjli.so", jre_str),
    ];

    let jli_path = match jli_candidates.iter().find(|p| Path::new(p).exists()) {
        Some(p) => p.clone(),
        None => return env.new_string(format!("ERROR: libjli.so not found in {}", jre_str)).unwrap().into_raw(),
    };

    let c_jli = CString::new(jli_path.clone()).unwrap();
    let result_msg = unsafe {
        let handle = dlopen(c_jli.as_ptr(), RTLD_LAZY | RTLD_GLOBAL);
        if handle.is_null() {
            let err_ptr = dlerror();
            let err = if !err_ptr.is_null() {
                CStr::from_ptr(err_ptr).to_string_lossy().into_owned()
            } else {
                "Unknown dlopen error".to_string()
            };
            format!("ERROR loading libjli.so: {}", err)
        } else {
            let sym_name = CString::new("JLI_Launch").unwrap();
            let sym = dlsym(handle, sym_name.as_ptr());
            if sym.is_null() {
                "ERROR: JLI_Launch symbol not found in libjli.so".to_string()
            } else {
                let jli_launch: JliLaunchFn = std::mem::transmute(sym);
                let arg0 = CString::new("java").unwrap();
                let arg1 = CString::new(format!("-Xmx{}m", xmx_mb)).unwrap();
                let arg2 = CString::new("-Djava.awt.headless=true").unwrap();
                let arg3 = CString::new("-cp").unwrap();
                let arg4 = CString::new(cp_str).unwrap();
                let arg5 = CString::new("-version").unwrap();

                let argv = [
                    arg0.as_ptr(),
                    arg1.as_ptr(),
                    arg2.as_ptr(),
                    arg3.as_ptr(),
                    arg4.as_ptr(),
                    arg5.as_ptr(),
                ];

                let full_ver = CString::new("21.0.0").unwrap();
                let dot_ver = CString::new("21.0").unwrap();
                let pname = CString::new("java").unwrap();
                let lname = CString::new("openjdk").unwrap();

                let code = jli_launch(
                    argv.len() as c_int,
                    argv.as_ptr(),
                    0,
                    std::ptr::null(),
                    0,
                    std::ptr::null(),
                    full_ver.as_ptr(),
                    dot_ver.as_ptr(),
                    pname.as_ptr(),
                    lname.as_ptr(),
                    0,
                    1,
                    0,
                    0,
                );
                format!("JLI_Launch finished with exit code: {} (libjli.so loaded ✓)", code)
            }
        }
    };

    env.new_string(result_msg).unwrap().into_raw()
}
