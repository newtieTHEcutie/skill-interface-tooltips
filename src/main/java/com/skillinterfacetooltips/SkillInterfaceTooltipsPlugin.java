
package com.skillinterfacetooltips;

import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
		name = "Skill Interface Tooltips",
		description = "Displays item combat stats and special attack information when hovering over skill guide items",
		tags = {"skills", "items", "combat", "stats", "special attack"}
)
public class SkillInterfaceTooltipsPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private SkillInterfaceTooltipsConfig config;

	@Inject
	private CombatItemHoverDetector hoverDetector;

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
		log.info("Skill Interface Tooltips started!");
	}

	@Override
	protected void shutDown()
	{
		eventBus.unregister(hoverDetector);
		overlayManager.remove(statsOverlay);
		log.info("Skill Interface Tooltips stopped!");
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			log.info("Skill Interface Tooltips is ready!");
		}
	}

	@Provides
	SkillInterfaceTooltipsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SkillInterfaceTooltipsConfig.class);
	}
}
