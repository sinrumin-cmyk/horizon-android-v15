//! Goes to crates/horizon-game/src/android.rs. The Android entry point lives in the crate that
//! can start the mod host: the client library cannot depend on it, the game crate can.
#![allow(unsafe_code)]
use winit::platform::android::activity::AndroidApp;

#[unsafe(no_mangle)]
fn android_main(app: AndroidApp) {
    // The client sets up HORIZON_HOME, the launcher's environment, logging and the crash handler
    // before the game reads any of them (`Options` needs them during startup).
    horizon_client::android::init(app);
    crate::main();
    horizon_client::android::flush();
}
