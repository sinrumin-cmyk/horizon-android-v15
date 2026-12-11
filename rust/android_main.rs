//! Goes to crates/horizon-game/src/android.rs. The Android entry point lives in the crate that
//! can start the mod host: the client library cannot depend on it, the game crate can.
#![allow(unsafe_code)]
use winit::platform::android::activity::AndroidApp;

/// Runs when the framework loads `libhorizon_game.so`, before android-activity spawns the
/// `android_main` thread. That thread hosts the event loop and the renderer, whose startup
/// future is deeper than Rust's 2 MiB default (the first menu build overflowed it). Give default
/// Rust threads the same 136 MiB the guest-stack crate reserves; guest threads still set their
/// own size explicitly.
extern "C" fn set_rust_stack() {
    // SAFETY: called by the loader/JVM before this library spawns any Rust thread.
    unsafe { std::env::set_var("RUST_MIN_STACK", "142606336") };
}

/// std reads `RUST_MIN_STACK` once, at the first thread spawn. A constructor runs at `dlopen`,
/// which is before android-activity creates the `android_main` thread; this does not depend on
/// `JNI_OnLoad` ordering.
#[used]
#[unsafe(link_section = ".init_array")]
static INIT_RUST_STACK: extern "C" fn() = set_rust_stack;

#[unsafe(no_mangle)]
pub extern "system" fn JNI_OnLoad(_vm: *mut std::ffi::c_void, _reserved: *mut std::ffi::c_void) -> i32 {
    set_rust_stack();
    0x0001_0006 // JNI_VERSION_1_6
}

#[unsafe(no_mangle)]
fn android_main(app: AndroidApp) {
    // The client sets up HORIZON_HOME, the launcher's environment, logging and the crash handler
    // before the game reads any of them (`Options` needs them during startup).
    horizon_client::android::init(app);
    crate::main();
    horizon_client::android::flush();
}
