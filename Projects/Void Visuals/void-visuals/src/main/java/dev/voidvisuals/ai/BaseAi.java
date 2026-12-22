package dev.voidvisuals.ai;

import com.google.gson.Gson;
import dev.voidvisuals.VoidVisuals;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Small neural networks that judge bases from how many blocks of each kind are around. They are part of the mod: no
 * account, no key and no internet. Trained by {@code tools/base-ai/train.py}, which also says what they learned from.
 */
public final class BaseAi {
    private static final String FOLDER = "/assets/voidvisuals/ai/";

    /** The trained numbers, as written by the training script. */
    private record Network(String[] inputs, String[] answers, double[] mean, double[] spread, double[][] hidden, double[] hiddenBias,
                           double[][] out, double[] outBias) {
        double[] run(double[] values) {
            double[] cells = new double[hidden.length];
            for (int i = 0; i < cells.length; i++) {
                double sum = hiddenBias[i];
                for (int j = 0; j < values.length; j++) {
                    sum += (Math.log1p(values[j]) - mean[j]) / spread[j] * hidden[i][j];
                }
                cells[i] = Math.tanh(sum);
            }
            double[] result = new double[out.length];
            for (int i = 0; i < result.length; i++) {
                double sum = outBias[i];
                for (int j = 0; j < cells.length; j++) {
                    sum += cells[j] * out[i][j];
                }
                result[i] = 1 / (1 + Math.exp(-sum));
            }
            return result;
        }
    }

    private static final Network BASE = load("base.json", Network.class);
    private static final Network GRIEF = load("grief.json", Network.class);

    private BaseAi() {
    }

    /** Reads a file that is part of the mod. */
    static <T> T load(String name, Class<T> type) {
        try (InputStream in = BaseAi.class.getResourceAsStream(FOLDER + name)) {
            if (in == null) {
                throw new IOException(name + " is missing");
            }
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), type);
        } catch (IOException e) {
            VoidVisuals.LOGGER.error("Could not load the base AI", e);
            throw new IllegalStateException(e);
        }
    }

    /** What the network wants to know about a place: the kinds of {@link BlockKinds}, and "villagers". */
    public static String[] inputs() {
        return BASE.inputs;
    }

    /** What {@link #judge} answers: "base" first, then the types of base. */
    public static String[] answers() {
        return BASE.answers;
    }

    /** How sure it is of each of the {@link #answers()}, from 0 to 1, given an amount for each of the {@link #inputs()}. */
    public static double[] judge(double[] amounts) {
        return BASE.run(amounts);
    }

    /**
     * How sure it is that a base was griefed, from 0 to 1.
     *
     * @param look made blocks; how many in a thousand of them stand loose, are at an edge, and have holes between
     *             them; fire; flowing lava; flowing water; items on the ground; containers
     */
    public static double griefed(double... look) {
        return GRIEF.run(look)[0];
    }
}
