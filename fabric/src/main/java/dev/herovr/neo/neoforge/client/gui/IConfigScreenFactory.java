package dev.herovr.neo.neoforge.client.gui;

import dev.herovr.neo.fml.ModContainer;
import net.minecraft.client.gui.screens.Screen;

public interface IConfigScreenFactory { Screen createScreen(ModContainer mod, Screen back); }
