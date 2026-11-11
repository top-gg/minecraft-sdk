package gg.top.minecraft.forge.compat

import net.minecraftforge.fml.ModList

internal fun modVersion(modId: String) = ModList.get().getModContainerById(modId).get().modInfo.version.toString()
