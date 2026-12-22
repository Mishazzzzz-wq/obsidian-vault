"""A neural network with one hidden layer, trained with Adam. The mod runs it in ai/BaseAi.java."""
import json, pathlib
import numpy as np

OUT = pathlib.Path(__file__).parent / '../../src/main/resources/assets/voidvisuals/ai'


class Net:
    def __init__(self, x, y, hidden, seed, steps=8000):
        rng = np.random.default_rng(seed)
        logs = np.log1p(x)
        self.mean, self.spread = logs.mean(0), logs.std(0) + 1e-6
        self.params = p = [rng.normal(0, .5, (x.shape[1], hidden)), np.zeros(hidden), rng.normal(0, .5, (hidden, y.shape[1])), np.zeros(y.shape[1])]
        m, v = [np.zeros_like(a) for a in p], [np.zeros_like(a) for a in p]
        for step in range(1, steps + 1):
            pick = rng.integers(len(x), size=256)
            inputs, middle, out = self.layers(x[pick])
            off = (out - y[pick]) / len(pick)
            back = off @ p[2].T * (1 - middle ** 2)
            grads = [inputs.T @ back + 1e-4 * p[0], back.sum(0), middle.T @ off + 1e-4 * p[2], off.sum(0)]
            for i, g in enumerate(grads):
                m[i] = .9 * m[i] + .1 * g
                v[i] = .999 * v[i] + .001 * g * g
                p[i] -= .005 * (.1 if step > steps * .75 else 1) * m[i] / (1 - .9 ** step) / (np.sqrt(v[i] / (1 - .999 ** step)) + 1e-8)

    def layers(self, x):
        inputs = (np.log1p(x) - self.mean) / self.spread
        middle = np.tanh(inputs @ self.params[0] + self.params[1])
        return inputs, middle, 1 / (1 + np.exp(-(middle @ self.params[2] + self.params[3])))

    def run(self, x):
        return self.layers(np.asarray(x, float))[2]

    def save(self, name, inputs, answers):
        layers = dict(mean=self.mean, spread=self.spread, hidden=self.params[0].T, hiddenBias=self.params[1], out=self.params[2].T, outBias=self.params[3])
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / f'{name}.json').write_text(json.dumps({'inputs': inputs, 'answers': answers, **{k: np.round(a, 4).tolist() for k, a in layers.items()}}) + '\n')
