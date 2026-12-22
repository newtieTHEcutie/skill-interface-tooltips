
package com.skillinterfacetooltips;

import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.callback.ClientThread;

@Slf4j
@PluginDescriptor(
		name = "Skill Interface Tooltips",
		description = "Displays customizable tooltips with detailed combat stats, equipment bonuses, attack speed, and special attack information for items in skill guides and the Collection Log.",
		tags = {"skills", "items", "combat", "stats", "special attack", "collection log"}
)
public class SkillInterfaceTooltipsPlugin extends Plugin
{
	@Inject
	private SkillInterfaceTooltipsConfig config;

	@Inject
	private CombatItemHoverDetector hoverDetector;

	@Inject
	private ClientThread clientThread;

	@Inject
	private NegativeItemWeightDatabase negativeItemWeightDatabase;

	@Inject
	private EventBus eventBus;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private CombatItemStatsOverlay statsOverlay;

	@Override
	protected void startUp()
	{
		eventBus.register(hoverDetector);
		overlayManager.add(statsOverlay);
		clientThread.invokeLater(() -> negativeItemWeightDatabase.initialize());

		log.info("Skill Interface Tooltips started!");
	}

	@Override
	protected void shutDown()
	{
		eventBus.unregister(hoverDetector);
		overlayManager.remove(statsOverlay);

		log.info("Skill Interface Tooltips stopped!");
	}

	@Provides
	SkillInterfaceTooltipsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SkillInterfaceTooltipsConfig.class);
	}
}
