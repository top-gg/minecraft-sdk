package gg.top.minecraft.config

import com.moandjiezana.toml.Toml
import gg.top.minecraft.api.models.config.PluginConfig
import java.nio.file.Files
import java.nio.file.Path

class ConfigService {
    companion object {
        private const val CONFIG_FILE = "topgg-config.toml"
    }

    fun load(configDir: Path): PluginConfig {
        val configFile = configDir.resolve(CONFIG_FILE)

        if (!Files.exists(configFile)) {
            Files.createDirectories(configDir)
            val defaults = ConfigService::class.java
                .getResourceAsStream("/topgg-config.toml")!!
                .bufferedReader().readText()
            Files.write(configFile, defaults.toByteArray())
        }

        return Toml().read(configFile.toFile()).to(PluginConfig::class.java)
    }
}
