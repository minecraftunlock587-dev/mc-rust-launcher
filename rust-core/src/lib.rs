use jni::JNIEnv;
use jni::objects::{JClass, JObject, JString};
use jni::sys::{jint, jstring};
use std::env;
use std::ffi::{CStr, CString};
use std::fs::{self, File};
use std::os::raw::{c_char, c_int, c_void};
use std::os::unix::io::AsRawFd;
use std::path::Path;

extern "C" {
    fn dlopen(filename: *const c_char, flag: c_int) -> *mut c_void;
    fn dlsym(handle: *mut c_void, symbol: *const c_char) -> *mut c_void;
    fn dlerror() -> *const c_char;
    fn dup2(oldfd: c_int, newfd: c_int) -> c_int;
}

const RTLD_LAZY: c_int = 1;
const RTLD_GLOBAL: c_int = 256;

type SetupBridgeWindowFn = unsafe extern "C" fn(*mut c_void, *mut c_void, *mut c_void);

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
pub extern "system" fn Java_com_mcrustlauncher_NativeCore_setGameSurface(
    env: JNIEnv,
    class: JClass,
    surface: JObject,
    width: jint,
    height: jint,
) -> jstring {
    env::set_var("WINDOW_WIDTH", width.to_string());
    env::set_var("WINDOW_HEIGHT", height.to_string());

    let mut status = format!("Surface {}x{} registered", width, height);

    unsafe {
        if let Ok(c_pojav) = CString::new("libpojavexec.so") {
            let handle = dlopen(c_pojav.as_ptr(), RTLD_LAZY | RTLD_GLOBAL);
            if !handle.is_null() {
                let candidates = [
                    "Java_net_kdt_pojavlaunch_utils_JREUtils_setupBridgeWindow",
                    "Java_org_lwjgl_glfw_CallbackBridge_nativeAttachThreadToOther",
                ];
                for sym_str in &candidates {
                    if let Ok(c_sym) = CString::new(*sym_str) {
                        let sym = dlsym(handle, c_sym.as_ptr());
                        if !sym.is_null() && *sym_str == candidates[0] {
                            let setup_fn: SetupBridgeWindowFn = std::mem::transmute(sym);
                            setup_fn(
                                env.get_raw() as *mut c_void,
                                class.as_raw() as *mut c_void,
                                surface.as_raw() as *mut c_void,
                            );
                            status = format!("BridgeWindow attached ({}x{})", width, height);
                            break;
                        }
                    }
                }
            }
        }
    }

    env.new_string(status).unwrap().into_raw()
}

unsafe fn preload_lib(path: &str) {
    if Path::new(path).exists() {
        if let Ok(c_path) = CString::new(path) {
            dlopen(c_path.as_ptr(), RTLD_LAZY | RTLD_GLOBAL);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_mcrustlauncher_NativeCore_bootJvm(
    mut env: JNIEnv,
    _class: JClass,
    jre_home: JString,
    mc_dir: JString,
    classpath: JString,
    username: JString,
    xmx_mb: jint,
    log_path: JString,
    native_lib_dir: JString,
) -> jstring {
    let jre_str: String = env.get_string(&jre_home).map(Into::into).unwrap_or_default();
    let mc_str: String = env.get_string(&mc_dir).map(Into::into).unwrap_or_default();
    let cp_str: String = env.get_string(&classpath).map(Into::into).unwrap_or_default();
    let user_str: String = env.get_string(&username).map(Into::into).unwrap_or_else(|_| "steve".into());
    let log_str: String = env.get_string(&log_path).map(Into::into).unwrap_or_default();
    let native_dir: String = env.get_string(&native_lib_dir).map(Into::into).unwrap_or_default();

    if let Ok(log_file) = File::create(&log_str) {
        let fd = log_file.as_raw_fd();
        unsafe {
            dup2(fd, 1);
            dup2(fd, 2);
        }
    }

    let index_dir = format!("{}/assets/indexes", mc_str);
    let _ = fs::create_dir_all(&index_dir);
    let index_file = format!("{}/17.json", index_dir);
    if !Path::new(&index_file).exists() {
        let _ = fs::write(&index_file, "{\"objects\":{}}");
    }

    let lib_dir = format!("{}/lib", jre_str);
    let server_dir = format!("{}/lib/server", jre_str);
    let ld_path = format!("{}:{}:/system/lib64:/vendor/lib64", server_dir, lib_dir);
    env::set_var("JAVA_HOME", &jre_str);
    env::set_var("LD_LIBRARY_PATH", &ld_path);

    env::set_var("POJAV_RENDERER", "opengles2");
    env::set_var("POJAV_NATIVEDIR", &native_dir);
    env::set_var("LIBGL_DEBUG", "1");
    env::set_var("WINDOW_WIDTH", "1280");
    env::set_var("WINDOW_HEIGHT", "720");
    env::set_var("LIBGL_ES", "2");
    env::set_var("LIBGL_GL", "21");
    env::set_var("LIBGL_MIPMAP", "3");
    env::set_var("LIBGL_NORMALIZE", "1");
    env::set_var("LIBGL_VSYNC", "0");
    env::set_var("LIBGL_NAME", format!("{}/libgl4es_114.so", native_dir));

    unsafe {
        let preload_order = [
            format!("{}/libjvm.so", server_dir),
            format!("{}/libjimage.so", lib_dir),
            format!("{}/libverify.so", lib_dir),
            format!("{}/libjava.so", lib_dir),
            format!("{}/libzip.so", lib_dir),
            format!("{}/libnet.so", lib_dir),
            format!("{}/libnio.so", lib_dir),
            format!("{}/libmanagement.so", lib_dir),
            format!("{}/libmanagement_ext.so", lib_dir),
            format!("{}/libgl4es_114.so", native_dir),
            format!("{}/libpojavexec.so", native_dir),
            format!("{}/libmojort.so", native_dir),
        ];
        for p in &preload_order {
            preload_lib(p);
        }
    }

    let jli_candidates = [
        format!("{}/lib/libjli.so", jre_str),
        format!("{}/lib/jli/libjli.so", jre_str),
    ];

    let jli_path = match jli_candidates.iter().find(|p| Path::new(p).exists()) {
        Some(p) => p.clone(),
        None => return env.new_string("ERROR: libjli.so not found").unwrap().into_raw(),
    };

    let c_jli = CString::new(jli_path).unwrap();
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
                "ERROR: JLI_Launch not found".to_string()
            } else {
                let jli_launch: JliLaunchFn = std::mem::transmute(sym);
                let assets_dir = format!("{}/assets", mc_str);
                let bridge_jar = format!("{}/lwjgl-glfw-classes.jar", mc_str);
                let final_cp = if Path::new(&bridge_jar).exists() {
                    format!("{}:{}", bridge_jar, cp_str)
                } else {
                    cp_str
                };

                let args_vec = vec![
                    CString::new("java").unwrap(),
                    CString::new(format!("-Xmx{}m", xmx_mb)).unwrap(),
                    CString::new("-Xms256m").unwrap(),
                    CString::new("-Djava.awt.headless=true").unwrap(),
                    CString::new(format!("-Djava.library.path={}:{}:{}", native_dir, server_dir, lib_dir)).unwrap(),
                    CString::new(format!("-Dorg.lwjgl.librarypath={}", native_dir)).unwrap(),
                    CString::new(format!("-Dorg.lwjgl.opengl.libname={}/libgl4es_114.so", native_dir)).unwrap(),
                    CString::new("-Dfabric.gameVersion=1.21.1").unwrap(),
                    CString::new("-Dorg.lwjgl.util.Debug=true").unwrap(),
                    CString::new("-cp").unwrap(),
                    CString::new(final_cp).unwrap(),
                    CString::new("net.fabricmc.loader.impl.launch.knot.KnotClient").unwrap(),
                    CString::new("--username").unwrap(),
                    CString::new(user_str).unwrap(),
                    CString::new("--version").unwrap(),
                    CString::new("1.21.1-fabric").unwrap(),
                    CString::new("--gameDir").unwrap(),
                    CString::new(mc_str).unwrap(),
                    CString::new("--assetsDir").unwrap(),
                    CString::new(assets_dir).unwrap(),
                    CString::new("--assetIndex").unwrap(),
                    CString::new("17").unwrap(),
                    CString::new("--uuid").unwrap(),
                    CString::new("00000000-0000-0000-0000-000000000000").unwrap(),
                    CString::new("--accessToken").unwrap(),
                    CString::new("0").unwrap(),
                    CString::new("--userType").unwrap(),
                    CString::new("legacy").unwrap(),
                    CString::new("--width").unwrap(),
                    CString::new("1280").unwrap(),
                    CString::new("--height").unwrap(),
                    CString::new("720").unwrap(),
                ];

                let argv: Vec<*const c_char> = args_vec.iter().map(|s| s.as_ptr()).collect();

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
                format!("Fabric KnotClient exited with code: {}", code)
            }
        }
    };

    env.new_string(result_msg).unwrap().into_raw()
}
