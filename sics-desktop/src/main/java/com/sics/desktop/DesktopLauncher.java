package com.sics.desktop;

/**
 * Non-Application launcher wrapper so jpackage and shaded/classpath JARs start JavaFX cleanly
 * without requiring javafx.* modules on the JVM boot module path.
 */
public final class DesktopLauncher {
    public static void main(String[] args) {
        if (System.getProperty("prism.forceGPU") == null) {
            System.setProperty("prism.forceGPU", "true");
        }
        DesktopApp.main(args);
    }
}
