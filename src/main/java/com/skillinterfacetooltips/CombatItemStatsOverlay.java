
package com.skillinterfacetooltips;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

@Singleton
public class CombatItemStatsOverlay extends Overlay
{
    private static final int PANEL_WIDTH = 270;
    private static final int PADDING = 9;
    private static final int HEADER_HEIGHT = 26;
    private static final int LINE_HEIGHT = 15;
    private static final int CONTENT_TOP_GAP = 3;
    private static final int SECTION_GAP = 3;

    // Dark RuneScape-inspired tooltip colors
    private static final Color BACKGROUND = new Color(32, 32, 32, 250);
    private static final Color HEADER_BACKGROUND = new Color(43, 43, 43, 250);
    private static final Color BORDER = new Color(12, 12, 12, 255);
    private static final Color DIVIDER = new Color(90, 90, 90, 220);

    // Text colors
    private static final Color GOLD = new Color(255, 205, 65);
    private static final Color POSITIVE = new Color(75, 220, 85);
    private static final Color NEGATIVE = new Color(235, 80, 80);
    private static final Color TEXT = new Color(245, 245, 235);

    private final Client client;
    private final CombatItemHoverDetector detector;
    private final SkillInterfaceTooltipsConfig config;
    private final ItemManager itemManager;

    @Inject
    private NegativeItemWeightDatabase negativeItemWeightDatabase;

    @Inject
    public CombatItemStatsOverlay(
            Client client,
            CombatItemHoverDetector detector,
            SkillInterfaceTooltipsConfig config,
            ItemManager itemManager)
    {
        this.client = client;
        this.detector = detector;
        this.config = config;
        this.itemManager = itemManager;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(OverlayPriority.HIGH);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!config.enableTooltips())
        {
            return null;
        }

        ItemEquipmentStats stats = config.showCombatStats()
                ? detector.getCurrentStats()
                : null;

        SpecialAttackDatabase.SpecialAttackInfo specialAttack =
                config.showSpecialAttackInfo()
                        ? detector.getCurrentSpecialAttack()
                        : null;

        if (stats == null && specialAttack == null)
        {
            return null;
        }

        Point mouse = client.getMouseCanvasPosition();

        if (mouse == null)
        {
            return null;
        }

        Font titleFont = new Font("SansSerif", Font.BOLD, 12);
        Font headingFont = new Font("SansSerif", Font.BOLD, 11);
        Font bodyFont = new Font("SansSerif", Font.PLAIN, 12);

        List<TooltipLine> lines = new ArrayList<>();
        List<TooltipLine> attackLines = new ArrayList<>();
        List<TooltipLine> defenceLines = new ArrayList<>();

        if (stats != null)
        {
            List<TooltipLine> attack = attackLines;

            addBonus(attack, "Stab", stats.getAstab(), bodyFont);
            addBonus(attack, "Slash", stats.getAslash(), bodyFont);
            addBonus(attack, "Crush", stats.getAcrush(), bodyFont);
            addBonus(attack, "Magic", stats.getAmagic(), bodyFont);
            addBonus(attack, "Ranged", stats.getArange(), bodyFont);

            List<TooltipLine> defence = defenceLines;

            addBonus(defence, "Stab", stats.getDstab(), bodyFont);
            addBonus(defence, "Slash", stats.getDslash(), bodyFont);
            addBonus(defence, "Crush", stats.getDcrush(), bodyFont);
            addBonus(defence, "Magic", stats.getDmagic(), bodyFont);
            addBonus(defence, "Ranged", stats.getDrange(), bodyFont);

            List<TooltipLine> other = new ArrayList<>();

            addBonus(other, "Strength", stats.getStr(), bodyFont);
            addBonus(other, "Prayer", stats.getPrayer(), bodyFont);

            if (stats.getRstr() != 0)
            {
                addBonus(other, "Ranged Strength", stats.getRstr(), bodyFont);
            }

            if (stats.getMdmg() != 0)
            {
                float magicDamage = stats.getMdmg();

                other.add(new TooltipLine(
                        "Magic Damage",
                        String.format(java.util.Locale.ROOT, "%+.0f%%", magicDamage),
                        magicDamage > 0 ? POSITIVE : NEGATIVE,
                        bodyFont,
                        false,
                        false
                ));
            }

            int itemId = detector.getCurrentItemId();

            if (itemId > 0)
            {
                Double weight = negativeItemWeightDatabase.getWeight(itemId);

                if (weight != null && weight < 0)
                {
                    other.add(new TooltipLine(
                            "Weight",
                            weight + " kg",
                            POSITIVE,
                            bodyFont,
                            false,
                            false
                    ));
                }
            }


            if (stats.getAspeed() > 0)
            {
                int ticks = stats.getAspeed();
                double seconds = ticks * 0.6;

                String attackSpeed;

                switch (config.attackSpeedDisplayMode())
                {
                    case TICKS:
                        attackSpeed = ticks + " ticks";
                        break;

                    case SECONDS:
                        attackSpeed = String.format(java.util.Locale.ROOT, "%.1f sec", seconds);
                        break;

                    case BOTH:
                    default:
                        attackSpeed = ticks + " ticks (" +
                                String.format(java.util.Locale.ROOT, "%.1f sec", seconds) + ")";
                        break;
                }

                other.add(new TooltipLine(
                        "Attack Speed",
                        attackSpeed,
                        TEXT,
                        bodyFont,
                        false,
                        false
                ));
            }

            if (stats.isTwoHanded())
            {
                other.add(new TooltipLine(
                        "Two-handed",
                        "Yes",
                        TEXT,
                        bodyFont,
                        false,
                        false
                ));
            }

            if (!other.isEmpty())
            {
                addSection(lines, "OTHER BONUSES", other, headingFont);
            }
        }

        if (specialAttack != null)
        {
            List<TooltipLine> special = new ArrayList<>();

            if (specialAttack.getSpecialAttack() != null)
            {
                special.add(new TooltipLine(
                        specialAttack.getSpecialAttack(),
                        null,
                        GOLD,
                        bodyFont,
                        false,
                        false
                ));
            }

            if (specialAttack.getEnergyCost() != null)
            {
                special.add(new TooltipLine(
                        "Energy",
                        specialAttack.getEnergyCost(),
                        GOLD,
                        bodyFont,
                        false,
                        false
                ));
            }

            if (specialAttack.getDescription() != null
                    && !specialAttack.getDescription().isEmpty())
            {
                special.add(new TooltipLine(
                        specialAttack.getDescription(),
                        null,
                        TEXT,
                        bodyFont,
                        false,
                        true
                ));
            }

            if (!special.isEmpty())
            {
                addSection(lines, "SPECIAL ATTACK", special, headingFont);
            }
        }

        if (lines.isEmpty() && attackLines.isEmpty() && defenceLines.isEmpty())
        {
            return null;
        }

        Graphics2D g = (Graphics2D) graphics.create();

        try
        {
            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            Font originalFont = g.getFont();
            Stroke originalStroke = g.getStroke();

            List<TooltipLine> wrappedLines = new ArrayList<>();

            for (TooltipLine line : lines)
            {
                g.setFont(line.font);
                FontMetrics metrics = g.getFontMetrics();

                if (line.description)
                {
                    wrappedLines.addAll(
                            wrapText(
                                    line,
                                    metrics,
                                    PANEL_WIDTH - (PADDING * 2)
                            )
                    );
                }
                else
                {
                    wrappedLines.add(line);
                }
            }

            int contentHeight = 0;

            for (TooltipLine line : wrappedLines)
            {
                if (line.heading)
                {
                    contentHeight += SECTION_GAP + 4;
                }

                contentHeight += LINE_HEIGHT;
            }

            boolean hasAttack = !attackLines.isEmpty();
            boolean hasDefence = !defenceLines.isEmpty();

            int combatHeight = 0;

            if (hasAttack || hasDefence)
            {
                int combatRows = Math.max(attackLines.size(), defenceLines.size());

                combatHeight += SECTION_GAP + 4;
                combatHeight += LINE_HEIGHT * (combatRows + 1);
            }

            int panelHeight = HEADER_HEIGHT
                    + CONTENT_TOP_GAP
                    + PADDING
                    + combatHeight
                    + contentHeight
                    + PADDING;

            double tooltipScale = config.tooltipSize() / 100.0;

            int scaledPanelWidth = (int) Math.ceil(PANEL_WIDTH * tooltipScale);
            int scaledPanelHeight = (int) Math.ceil(panelHeight * tooltipScale);

            int x;
            int y = mouse.getY() + (int) Math.ceil(16 * tooltipScale);

            int scaledOffset = (int) Math.ceil(12 * tooltipScale);
            int mouseOffset = (int) Math.ceil(16 * tooltipScale);

            if (detector.isHoveringCollectionLogItem())
            {
                x = mouse.getX() - scaledPanelWidth - mouseOffset;
            }
            else
            {
                x = mouse.getX() + mouseOffset;
            }

            if (client.getCanvas() != null)
            {
                int canvasWidth = client.getCanvas().getWidth();
                int canvasHeight = client.getCanvas().getHeight();

                if (x + scaledPanelWidth > canvasWidth)
                {
                    x = mouse.getX() - scaledPanelWidth - scaledOffset;
                }

                if (y + scaledPanelHeight > canvasHeight)
                {
                    y = mouse.getY() - scaledPanelHeight - scaledOffset;
                }

                x = Math.max(0, Math.min(x, canvasWidth - scaledPanelWidth));
                y = Math.max(0, Math.min(y, canvasHeight - scaledPanelHeight));
            }

            g.translate(
                    x * (1.0 - tooltipScale),
                    y * (1.0 - tooltipScale)
            );
            g.scale(tooltipScale, tooltipScale);

            // Main background
            g.setColor(BACKGROUND);
            g.fillRoundRect(x, y, PANEL_WIDTH, panelHeight, 4, 4);

            // Header background
            g.setColor(HEADER_BACKGROUND);
            g.fillRoundRect(
                    x + 1,
                    y + 1,
                    PANEL_WIDTH - 2,
                    HEADER_HEIGHT,
                    4,
                    4
            );

            // Border
            g.setColor(BORDER);
            g.setStroke(new BasicStroke(2));
            g.drawRoundRect(x, y, PANEL_WIDTH, panelHeight, 4, 4);

            // Header title
            g.setFont(titleFont);
            g.setColor(GOLD);
            g.drawString("ITEM INFORMATION", x + PADDING, y + 18);

            // Header divider
            g.setColor(DIVIDER);
            g.setStroke(new BasicStroke(1));
            g.drawLine(
                    x + PADDING,
                    y + HEADER_HEIGHT,
                    x + PANEL_WIDTH - PADDING,
                    y + HEADER_HEIGHT
            );

            int textY = y + HEADER_HEIGHT + CONTENT_TOP_GAP + PADDING + 12;

            boolean hasCombat = hasAttack || hasDefence;
            boolean firstSection = !hasCombat;

// Draw Attack and Defence side by side when both have bonuses.
            if (hasCombat)
            {
                textY += SECTION_GAP;

                int combatRows = Math.max(attackLines.size(), defenceLines.size());

                g.setFont(headingFont);
                g.setColor(GOLD);

                int leftX = x + PADDING;
                int rightX = x + PANEL_WIDTH - PADDING;
                int middleX = x + PANEL_WIDTH / 2;

                FontMetrics headingMetrics = g.getFontMetrics();

                if (hasAttack && hasDefence)
                {
                    int leftCenter = (leftX + middleX) / 2;
                    int rightCenter = (middleX + rightX) / 2;

                    String attackTitle = "ATTACK BONUSES";
                    String defenceTitle = "DEFENCE BONUSES";

                    g.drawString(
                            attackTitle,
                            leftCenter - headingMetrics.stringWidth(attackTitle) / 2,
                            textY
                    );

                    g.drawString(
                            defenceTitle,
                            rightCenter - headingMetrics.stringWidth(defenceTitle) / 2,
                            textY
                    );
                }
                else
                {
                    String title = hasAttack ? "ATTACK BONUSES" : "DEFENCE BONUSES";
                    g.drawString(title, leftX, textY);
                }

                textY += LINE_HEIGHT;

                g.setColor(DIVIDER);
                g.setStroke(new BasicStroke(1));

                if (hasAttack && hasDefence)
                {
                    g.drawLine(leftX, textY - 10, middleX - 8, textY - 10);
                    g.drawLine(middleX + 8, textY - 10, rightX, textY - 10);
                }
                else
                {
                    g.drawLine(leftX, textY - 10, rightX, textY - 10);
                }

                textY += 3;

                for (int i = 0; i < combatRows; i++)
                {
                    if (hasAttack && i < attackLines.size())
                    {
                        TooltipLine line = attackLines.get(i);
                        g.setFont(line.font);
                        g.setColor(line.color);

                        g.drawString(line.text, leftX, textY);

                        FontMetrics metrics = g.getFontMetrics();
                        int valueWidth = metrics.stringWidth(line.value);

                        int valueX = hasDefence
                                ? middleX - 8 - valueWidth
                                : rightX - valueWidth;

                        g.drawString(line.value, valueX, textY);
                    }

                    if (hasDefence && i < defenceLines.size())
                    {
                        TooltipLine line = defenceLines.get(i);
                        g.setFont(line.font);
                        g.setColor(line.color);

                        int columnX = hasAttack ? middleX + 8 : leftX;

                        g.drawString(line.text, columnX, textY);

                        FontMetrics metrics = g.getFontMetrics();
                        int valueWidth = metrics.stringWidth(line.value);

                        g.drawString(line.value, rightX - valueWidth, textY);
                    }

                    textY += LINE_HEIGHT;
                }

                firstSection = false;
            }

            for (TooltipLine line : wrappedLines)
            {
                if (line.heading)
                {
                    textY += SECTION_GAP;

                    if (!firstSection)
                    {
                        g.setColor(DIVIDER);
                        g.setStroke(new BasicStroke(1));
                        g.drawLine(
                                x + PADDING,
                                textY - 10,
                                x + PANEL_WIDTH - PADDING,
                                textY - 10
                        );
                    }

                    firstSection = false;
                }

                g.setFont(line.font);
                g.setColor(line.color);

                if (line.value != null)
                {
                    g.drawString(line.text, x + PADDING, textY);

                    FontMetrics metrics = g.getFontMetrics();
                    int valueWidth = metrics.stringWidth(line.value);

                    g.drawString(
                            line.value,
                            x + PANEL_WIDTH - PADDING - valueWidth,
                            textY
                    );
                }
                else
                {
                    g.drawString(line.text, x + PADDING, textY);
                }

                textY += LINE_HEIGHT;
            }

            g.setFont(originalFont);
            g.setStroke(originalStroke);
        }
        finally
        {
            g.dispose();
        }

        return null;
    }

    private void addSection(
            List<TooltipLine> lines,
            String heading,
            List<TooltipLine> content,
            Font headingFont)
    {
        lines.add(new TooltipLine(
                heading,
                null,
                GOLD,
                headingFont,
                true,
                false
        ));

        lines.addAll(content);
    }

    private void addBonus(
            List<TooltipLine> lines,
            String label,
            int value,
            Font font)
    {
        if (value == 0)
        {
            return;
        }

        String formattedValue = value > 0
                ? "+" + value
                : String.valueOf(value);

        Color valueColor = value > 0 ? POSITIVE : NEGATIVE;

        lines.add(new TooltipLine(
                label,
                formattedValue,
                valueColor,
                font,
                false,
                false
        ));
    }

    private List<TooltipLine> wrapText(
            TooltipLine line,
            FontMetrics metrics,
            int maxWidth)
    {
        List<TooltipLine> result = new ArrayList<>();

        if (line.text == null || line.text.isEmpty())
        {
            return result;
        }

        StringBuilder currentLine = new StringBuilder();

        for (String word : line.text.split("\\s+"))
        {
            String candidate = currentLine.length() == 0
                    ? word
                    : currentLine + " " + word;

            if (metrics.stringWidth(candidate) <= maxWidth)
            {
                currentLine.setLength(0);
                currentLine.append(candidate);
            }
            else
            {
                if (currentLine.length() > 0)
                {
                    result.add(new TooltipLine(
                            currentLine.toString(),
                            null,
                            line.color,
                            line.font,
                            false,
                            true
                    ));

                    currentLine.setLength(0);
                }

                while (metrics.stringWidth(word) > maxWidth)
                {
                    int splitIndex = word.length();

                    while (splitIndex > 1
                            && metrics.stringWidth(
                            word.substring(0, splitIndex)
                    ) > maxWidth)
                    {
                        splitIndex--;
                    }

                    result.add(new TooltipLine(
                            word.substring(0, splitIndex),
                            null,
                            line.color,
                            line.font,
                            false,
                            true
                    ));

                    word = word.substring(splitIndex);
                }

                currentLine.append(word);
            }
        }

        if (currentLine.length() > 0)
        {
            result.add(new TooltipLine(
                    currentLine.toString(),
                    null,
                    line.color,
                    line.font,
                    false,
                    true
            ));
        }

        return result;
    }

    private static class TooltipLine
    {
        private final String text;
        private final String value;
        private final Color color;
        private final Font font;
        private final boolean heading;
        private final boolean description;

        private TooltipLine(
                String text,
                String value,
                Color color,
                Font font,
                boolean heading,
                boolean description)
        {
            this.text = text;
            this.value = value;
            this.color = color;
            this.font = font;
            this.heading = heading;
            this.description = description;
        }
    }
}