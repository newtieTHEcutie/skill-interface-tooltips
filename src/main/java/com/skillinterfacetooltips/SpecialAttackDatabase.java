
package com.skillinterfacetooltips;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Singleton
public class SpecialAttackDatabase
{
    private static final String RESOURCE_PATH =
            "/com/skillinterfacetooltips/special_attacks_by_item_id.json";

    private final Gson gson;

    private final Map<Integer, SpecialAttackInfo> attacks;

    @Inject
    public SpecialAttackDatabase(Gson gson)
    {
        this.gson = gson;
        attacks = Collections.unmodifiableMap(loadDatabase());
    }

    public SpecialAttackInfo get(int itemId)
    {
        return attacks.get(itemId);
    }

    private Map<Integer, SpecialAttackInfo> loadDatabase()
    {
        Map<Integer, SpecialAttackInfo> result = new HashMap<>();

        try (InputStream stream =
                     getClass().getResourceAsStream(RESOURCE_PATH))
        {
            if (stream == null)
            {
                return result;
            }

            InputStreamReader reader =
                    new InputStreamReader(stream, StandardCharsets.UTF_8);

            JsonObject root = gson.fromJson(reader, JsonObject.class);

            if (root == null || !root.has("items")
                    || !root.get("items").isJsonObject())
            {
                return result;
            }

            JsonObject items = root.getAsJsonObject("items");

            for (Map.Entry<String, JsonElement> entry
                    : items.entrySet())
            {
                try
                {
                    int itemId = Integer.parseInt(entry.getKey());

                    if (!entry.getValue().isJsonObject())
                    {
                        continue;
                    }

                    JsonObject item = entry.getValue().getAsJsonObject();

                    String specialAttack =
                            getString(item, "specialAttack");

                    String energyCost =
                            getEnergyCost(item.get("energyCost"));

                    String description =
                            getString(item, "description");

                    String tooltip =
                            getString(item, "tooltip");

                    if (description == null || description.isEmpty())
                    {
                        description = tooltip;
                    }

                    SpecialAttackInfo info = new SpecialAttackInfo(
                            specialAttack,
                            energyCost,
                            description
                    );

                    result.put(itemId, info);
                }
                catch (Exception e)
                {
                    // Skip malformed individual entries.
                }
            }
        }
        catch (Exception e)
        {
            // Return any entries successfully loaded.
        }

        return result;
    }

    private String getString(JsonObject object, String key)
    {
        if (object == null || !object.has(key)
                || object.get(key).isJsonNull())
        {
            return null;
        }

        return object.get(key).getAsString();
    }

    private String getEnergyCost(JsonElement element)
    {
        if (element == null || element.isJsonNull())
        {
            return null;
        }

        if (element.isJsonArray())
        {
            JsonArray array = element.getAsJsonArray();
            StringBuilder result = new StringBuilder();

            for (JsonElement value : array)
            {
                if (result.length() > 0)
                {
                    result.append(" / ");
                }

                result.append(value.getAsString());
            }

            return result.toString();
        }

        return element.getAsString();
    }

    public static class SpecialAttackInfo
    {
        private final String specialAttack;
        private final String energyCost;
        private final String description;

        public SpecialAttackInfo(
                String specialAttack,
                String energyCost,
                String description)
        {
            this.specialAttack = specialAttack;
            this.energyCost = energyCost;
            this.description = description;
        }

        public String getSpecialAttack()
        {
            return specialAttack;
        }

        public String getEnergyCost()
        {
            return energyCost;
        }

        public String getDescription()
        {
            return description;
        }
    }
}
