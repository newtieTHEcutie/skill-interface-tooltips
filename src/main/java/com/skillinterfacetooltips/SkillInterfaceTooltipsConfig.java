
package com.skillinterfacetooltips;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("skillinterfacetooltips")
public interface SkillInterfaceTooltipsConfig extends Config
{
    @ConfigItem(
            keyName = "enableTooltips",
            name = "Enable Tooltips",
            description = "Enable or disable all plugin tooltips",
            position = 0
    )
    default boolean enableTooltips()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showCombatStats",
            name = "Show Combat Stats",
            description = "Display combat bonuses when hovering over items",
            position = 1
    )
    default boolean showCombatStats()
    {
        return true;
    }

    @ConfigItem(
            keyName = "showSpecialAttackInfo",
            name = "Show Special Attack Information",
            description = "Display special attack information when available",
            position = 2
    )
    default boolean showSpecialAttackInfo()
    {
        return true;
    }

    enum AttackSpeedDisplayMode
    {
        TICKS,
        SECONDS,
        BOTH
    }

    @ConfigItem(
            keyName = "attackSpeedDisplayMode",
            name = "Attack Speed Display",
            description = "Choose whether attack speed is displayed in ticks, seconds, or both",
            position = 4
    )
    default AttackSpeedDisplayMode attackSpeedDisplayMode()
    {
        return AttackSpeedDisplayMode.BOTH;
    }

    @Range(
            min = 50,
            max = 150
    )
    @ConfigItem(
            keyName = "tooltipSize",
            name = "Tooltip Size",
            description = "Adjust the size of the item information tooltip (50%–150%).",
            position = 5
    )
    default int tooltipSize()
    {
        return 100;
    }


}
