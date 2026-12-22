
package com.skillinterfacetooltips;

import net.runelite.api.Point;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.api.events.ClientTick;

import net.runelite.client.eventbus.Subscribe;

import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.api.gameval.InterfaceID;

import javax.inject.Inject;
import javax.inject.Singleton;

import java.awt.Rectangle;

@Singleton
public class CombatItemHoverDetector
{
    private static final int SKILL_ITEM_WIDGET_ID = 56360981;

    @Inject
    private Client client;

    @Inject
    private ItemManager itemManager;

    @Inject
    private SpecialAttackDatabase specialAttackDatabase;

    private SpecialAttackDatabase.SpecialAttackInfo currentSpecialAttack;

    private int lastItemId = -1;
    private int lastWidgetId = -1;

    private int currentItemId = -1;
    private ItemEquipmentStats currentStats;

    private boolean foundSkillItemThisTick = false;

    private boolean hoveringCollectionLogItem = false;

    public boolean isHoveringCollectionLogItem()
    {
        return hoveringCollectionLogItem;
    }

    public Rectangle getSkillGuideBounds()
    {
        Widget widget = client.getWidget(SKILL_ITEM_WIDGET_ID);

        return widget != null && !widget.isHidden()
                ? widget.getBounds()
                : null;
    }

    public Rectangle getCollectionLogBounds()
    {
        Widget widget = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);

        return widget != null && !widget.isHidden()
                ? widget.getBounds()
                : null;
    }

    public int getCurrentItemId()
    {
        return currentItemId;
    }

    public ItemEquipmentStats getCurrentStats()
    {
        return currentStats;
    }

    public SpecialAttackDatabase.SpecialAttackInfo getCurrentSpecialAttack()
    {
        return currentSpecialAttack;
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {

        foundSkillItemThisTick = false;
        hoveringCollectionLogItem = false;

        Point mouse = client.getMouseCanvasPosition();

        if (mouse == null)
        {
            clearHoveredItem();
            return;
        }

        Widget[] roots = client.getWidgetRoots();

        if (roots == null)
        {
            clearHoveredItem();
            return;
        }

        for (Widget root : roots)
        {
            inspectWidget(root, mouse);
        }

        Widget collectionItems =
                client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);

        if (collectionItems != null)
        {
            Widget[] children = collectionItems.getDynamicChildren();

            if (children != null)
            {
                for (Widget child : children)
                {
                    if (child == null || child.isHidden())
                    {
                        continue;
                    }

                    Rectangle bounds = child.getBounds();

                    if (child.getItemId() > 0 &&
                            bounds != null &&
                            bounds.contains(mouse.getX(), mouse.getY()))
                    {
                        foundSkillItemThisTick = true;
                        hoveringCollectionLogItem = true;

                        int itemId = child.getItemId();

                        if (itemId != lastItemId)
                        {
                            lastItemId = itemId;
                            lastWidgetId = child.getId();

                            processNewItem(itemId);
                        }

                        break;
                    }
                }
            }
        }

        // Clear the overlay if no skill-guide item is hovered.
        if (!foundSkillItemThisTick)
        {
            clearHoveredItem();
        }
    }

    private void inspectWidget(Widget widget, Point mouse)
    {
        if (widget == null || widget.isHidden())
        {
            return;
        }

        Rectangle bounds = widget.getBounds();

        // Skip widgets that cannot contain the mouse.
        if (bounds == null ||
                !bounds.contains(mouse.getX(), mouse.getY()))
        {
            return;
        }

        int itemId = widget.getItemId();

        if (itemId > 0 &&
                widget.getId() == SKILL_ITEM_WIDGET_ID)
        {
            foundSkillItemThisTick = true;

            int widgetId = widget.getId();

            // Only process an item when the hovered item changes.
            if (itemId != lastItemId ||
                    widgetId != lastWidgetId)
            {
                lastItemId = itemId;
                lastWidgetId = widgetId;

                processNewItem(itemId);
            }
        }

        inspectChildren(widget.getDynamicChildren(), mouse);
        inspectChildren(widget.getStaticChildren(), mouse);
        inspectChildren(widget.getNestedChildren(), mouse);
    }

    private void processNewItem(int itemId)
    {
        currentItemId = -1;
        currentStats = null;

        // Look up special attack information using the hovered skill-guide item ID.
        currentSpecialAttack = specialAttackDatabase.get(itemId);

        // Retrieve combat stats only once per hover.
        ItemStats stats = itemManager.getItemStats(itemId);

        if (stats != null && stats.isEquipable())
        {
            ItemEquipmentStats equipment = stats.getEquipment();

            if (equipment != null)
            {
                currentItemId = itemId;
                currentStats = equipment;
            }
        }
    }

    private void clearHoveredItem()
    {
        currentItemId = -1;
        currentStats = null;
        currentSpecialAttack = null;

        lastItemId = -1;
        lastWidgetId = -1;
    }

    private void inspectChildren(Widget[] children, Point mouse)
    {
        if (children == null)
        {
            return;
        }

        for (Widget child : children)
        {
            inspectWidget(child, mouse);
        }
    }
}
