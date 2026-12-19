
package com.skillinterfacetooltips;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.game.ItemManager;

@Singleton
public class NegativeItemWeightDatabase
{
    private static final String RESOURCE_PATH =
            "/com/skillinterfacetooltips/negative_item_weights.json";

    private final ItemManager itemManager;
    private final Map<Integer, Double> rawWeights;

    private Map<Integer, Double> canonicalWeights = Collections.emptyMap();
    private boolean initialized;

    @Inject
    public NegativeItemWeightDatabase(Gson gson, ItemManager itemManager)
    {
        this.itemManager = itemManager;

        Type type = new TypeToken<Map<Integer, Double>>() {}.getType();

        try (InputStream input = getClass().getResourceAsStream(RESOURCE_PATH))
        {
            if (input == null)
            {
                throw new IllegalStateException(
                        "Could not find negative item weights database");
            }

            try (InputStreamReader reader =
                         new InputStreamReader(input, StandardCharsets.UTF_8))
            {
                Map<Integer, Double> loadedWeights = gson.fromJson(reader, type);

                rawWeights = loadedWeights == null
                        ? Collections.emptyMap()
                        : Collections.unmodifiableMap(loadedWeights);
            }
        }
        catch (IOException e)
        {
            throw new IllegalStateException(
                    "Could not load negative item weights database", e);
        }
    }

    public void initialize()
    {
        if (initialized)
        {
            return;
        }

        Map<Integer, Double> mappedWeights = new HashMap<>();

        for (Map.Entry<Integer, Double> entry : rawWeights.entrySet())
        {
            int canonicalId = itemManager.canonicalize(entry.getKey());
            mappedWeights.put(canonicalId, entry.getValue());
        }

        canonicalWeights = Collections.unmodifiableMap(mappedWeights);
        initialized = true;
    }

    public Double getWeight(int itemId)
    {
        if (!initialized)
        {
            return null;
        }

        int canonicalId = itemManager.canonicalize(itemId);
        return canonicalWeights.get(canonicalId);
    }
}
