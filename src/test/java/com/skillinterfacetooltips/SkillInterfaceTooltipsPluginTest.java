package com.skillinterfacetooltips;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class SkillInterfaceTooltipsPluginTest
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(SkillInterfaceTooltipsPlugin.class);
        RuneLite.main(args);
    }
}