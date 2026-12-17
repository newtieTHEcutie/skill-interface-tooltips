
package com.skillinterfacetooltips;

import net.runelite.api.Point;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.widgets.Widget;
import net.runelite.api.events.ClientTick;

import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.api.Node;
import net.runelite.api.IntegerNode;

import javax.inject.Inject;
import javax.inject.Singleton;

import lombok.extern.slf4j.Slf4j;

import java.awt.Rectangle;

@Slf4j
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

                processNewItem(widget, itemId);
            }
        }

        inspectChildren(widget.getDynamicChildren(), mouse);
        inspectChildren(widget.getStaticChildren(), mouse);
        inspectChildren(widget.getNestedChildren(), mouse);
    }

    private void processNewItem(Widget widget, int itemId)
    {
        currentItemId = -1;
        currentStats = null;

        // Look up special attack information using the hovered skill-guide item ID.
        currentSpecialAttack = specialAttackDatabase.get(itemId);

        if (currentSpecialAttack != null)
        {
            log.info(
                    "SPECIAL ATTACK | Item: {} | Name: {} | Cost: {}",
                    itemId,
                    currentSpecialAttack.getSpecialAttack(),
                    currentSpecialAttack.getEnergyCost()
            );
        }
        else
        {
            log.info("SPECIAL ATTACK | No database entry for item: {}", itemId);
        }

        // SPECIAL ATTACK INVESTIGATION:
        // Retrieve and log the item definition only once per hover.
        ItemComposition item =
                itemManager.getItemComposition(itemId);

        if (item != null)
        {
            log.info(
                    "ITEM LOOKUP | Hovered ID={} | Definition ID={} | Name={}",
                    itemId,
                    item.getId(),
                    item.getName()
            );

            // Log the actual parameter map contents.
            logItemParams(item);
        }

        // Retrieve combat stats only once per hover.
        ItemStats stats = itemManager.getItemStats(itemId);

        if (stats != null && stats.isEquipable())
        {
            ItemEquipmentStats equipment = stats.getEquipment();

            if (equipment != null)
            {
                currentItemId = itemId;
                currentStats = equipment;

                log.info(
                        "COMBAT STATS | Item: {} | Stab: {} | Slash: {} | Crush: {} | Magic: {} | Ranged: {} | Strength: {}",
                        itemId,
                        equipment.getAstab(),
                        equipment.getAslash(),
                        equipment.getAcrush(),
                        equipment.getAmagic(),
                        equipment.getArange(),
                        equipment.getStr()
                );
            }
        }
        else
        {
            log.info(
                    "No equipment stats available for item: {}",
                    itemId
            );
        }

        // Log widget hierarchy once per newly hovered item.
        Widget parent = widget.getParent();

        Widget grandParent = parent != null
                ? parent.getParent()
                : null;

        log.info(
                "HOVERED WIDGET | ID={} | Index={} | Type={} | ItemID={} | Bounds={} | ParentID={} | Hidden={} | ItemQuantity={}",
                widget.getId(),
                widget.getIndex(),
                widget.getType(),
                widget.getItemId(),
                widget.getBounds(),
                widget.getParentId(),
                widget.isHidden(),
                widget.getItemQuantity()
        );

        if (grandParent != null)
        {
            inspectContainer(grandParent);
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

    private void inspectContainer(Widget container)
    {
        if (container == null)
        {
            return;
        }

        log.info(
                "CONTAINER: ID={} | Type={} | Bounds={} | Hidden={}",
                container.getId(),
                container.getType(),
                container.getBounds(),
                container.isHidden()
        );

        log.info("----- STATIC CHILDREN -----");
        logWidgetChildren(container.getStaticChildren());

        log.info("----- DYNAMIC CHILDREN -----");
        logWidgetChildren(container.getDynamicChildren());

        log.info("----- NESTED CHILDREN -----");
        logWidgetChildren(container.getNestedChildren());
    }

    private void logWidgetChildren(Widget[] children)
    {
        if (children == null)
        {
            return;
        }

        for (Widget child : children)
        {
            if (child == null)
            {
                continue;
            }

            log.info(
                    "CHILD: ID={} | Index={} | Type={} | ItemID={} | Bounds={} | Text={} | Hidden={}",
                    child.getId(),
                    child.getIndex(),
                    child.getType(),
                    child.getItemId(),
                    child.getBounds(),
                    child.getText(),
                    child.isHidden()
            );
        }
    }

    private void logItemParams(ItemComposition item)
    {
        if (item.getParams() == null)
        {
            log.info("ITEM PARAMS | No parameters found");
            return;
        }

        for (Node node : item.getParams())
        {
            if (node instanceof IntegerNode)
            {
                IntegerNode intNode = (IntegerNode) node;

                log.info(
                        "ITEM PARAM | Item={} | Key={} | Value={}",
                        item.getId(),
                        node.getHash(),
                        intNode.getValue()
                );
            }
            else
            {
                log.info(
                        "ITEM PARAM | Item={} | Key={} | NodeType={}",
                        item.getId(),
                        node.getHash(),
                        node.getClass().getName()
                );
            }
        }
    }

}
