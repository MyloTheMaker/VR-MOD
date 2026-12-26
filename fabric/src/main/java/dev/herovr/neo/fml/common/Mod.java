package dev.herovr.neo.fml.common;

/** Only so the shared code compiles; Fabric starts it from fabric.mod.json. */
public @interface Mod {
    String value();
    dev.herovr.neo.api.distmarker.Dist[] dist() default {};
}
