let bridge_jar = format!("{}/lwjgl-glfw-classes.jar", mc_str);
let final_cp = if Path::new(&bridge_jar).exists() {
    format!("{}:{}", bridge_jar, cp_str)
} else {
    cp_str
};
