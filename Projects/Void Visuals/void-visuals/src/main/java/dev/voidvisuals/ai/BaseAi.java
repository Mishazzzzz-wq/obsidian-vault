package dev.voidvisuals.ai;

import com.google.gson.Gson;
import dev.voidvisuals.VoidVisuals;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * A small neural network that says how likely a place is a good base, from how many blocks of each kind are around.
 * It is part of the mod: no account, no key and no internet. Trained by {@code tools/base-ai/train.py}, which also
 * says what it learned from.
 */
public final class BaseAi {
    private static final String FILE = "/assets/voidvisuals/ai/base.json";

    /** The trained numbers, as written by the training script. */
    private record Network(String[] kinds, double[] mean, double[] spread, double[][] hidden, double[] hiddenBias, double[] out, double outBias) {
    }

    private static final Network NETWORK = load();

    private BaseAi() {
    }

    private static Network load() {
        try (InputStream in = BaseAi.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IOException(FILE + " is missing");
            }
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Network.class);
        } catch (IOException e) {
            VoidVisuals.LOGGER.error("Could not load the base AI", e);
            return null;
        }
    }

    /**
     * How sure it is of a good base, from 0 to 1.
     *
     * @param counts blocks in the 5x5 chunks around the place: redstone, hoppers, storage, workshop, farms, building,
     *               blocks that never generate, bells
     */
    public static double judge(int... counts) {
        if (NETWORK == null || counts.length != NETWORK.mean.length) {
            return 0;
        }
        double sum = NETWORK.outBias;
        for (int i = 0; i < NETWORK.hidden.length; i++) {
            double cell = NETWORK.hiddenBias[i];
            for (int j = 0; j < counts.length; j++) {
                cell += (Math.log1p(counts[j]) - NETWORK.mean[j]) / NETWORK.spread[j] * NETWORK.hidden[i][j];
            }
            sum += Math.tanh(cell) * NETWORK.out[i];
        }
        return 1 / (1 + Math.exp(-sum));
    }
}
