"""Trains the small neural network with which Base Hunter judges a place, and writes it into the mod.

    python3 train.py        (needs numpy, takes under a minute)

Input: how many blocks of each kind are in the 5x5 chunks around a place. Output: how sure it is of a good base.

- natural.csv holds real counts from untouched terrain (villages, mansions, strongholds, trial chambers, bastions,
  end cities, mineshafts ...). None of these are bases.
- Player builds are simulated: nobody has a big list of real bases, so `BASES` and `NOT_BASES` below describe them.
  Change those to teach it something else.
"""
import csv, json, pathlib
import numpy as np

HERE = pathlib.Path(__file__).parent
OUT = HERE / '../../src/main/resources/assets/voidvisuals/ai/base.json'
KINDS = ['redstone', 'hoppers', 'storage', 'workshop', 'farms', 'building', 'rare', 'bells']
HIDDEN = 12
rng = np.random.default_rng(7)

# kind: (chance to be there at all, low, high); amounts in between are spread evenly on a log scale
BASES = {
    'storage base': dict(storage=(1, 25, 500), hoppers=(.7, 3, 120), workshop=(1, 4, 40), redstone=(.6, 3, 150), farms=(.5, 10, 500), building=(.5, 5, 400), rare=(.95, 1, 40)),
    'house': dict(storage=(1, 10, 60), hoppers=(.4, 1, 10), workshop=(1, 3, 25), redstone=(.3, 1, 20), farms=(.8, 30, 500), building=(.7, 5, 150), rare=(.9, 1, 8)),
    'farm': dict(storage=(1, 8, 100), hoppers=(.95, 8, 200), workshop=(.7, 1, 15), redstone=(.9, 10, 400), farms=(.6, 50, 2000), building=(.6, 10, 500), rare=(.9, 3, 150)),
    'stash': dict(storage=(1, 30, 400), hoppers=(.2, 1, 5), workshop=(.4, 1, 4), rare=(.8, 1, 100)),
}
NOT_BASES = {
    'shelter': dict(storage=(.8, 1, 7), workshop=(1, 1, 5), farms=(.3, 1, 40), building=(.2, 1, 10), rare=(.3, 1, 2)),
    'emptied base': dict(storage=(.6, 1, 6), hoppers=(.3, 1, 4), workshop=(.7, 1, 10), redstone=(.5, 1, 30), farms=(.4, 5, 200), building=(.6, 5, 200), rare=(.5, 1, 4)),
    'railway or road': dict(storage=(.3, 1, 3), redstone=(1, 10, 400), building=(.5, 10, 400), rare=(.8, 10, 400)),
    'field': dict(storage=(.4, 1, 3), workshop=(.4, 1, 3), farms=(1, 50, 1500)),
    'drop spot': dict(storage=(1, 1, 6), rare=(.9, 1, 5)),
    'nothing': {},
}


def build(plan):
    counts = np.zeros(len(KINDS))
    for kind, (chance, low, high) in plan.items():
        if rng.random() < chance:
            counts[KINDS.index(kind)] = round(np.exp(rng.uniform(np.log(low), np.log(high))))
    return counts


def simulate(terrain, amount):
    """Player builds placed in random natural areas."""
    x, y, names = [], [], []
    for good, plans in ((1, BASES), (0, NOT_BASES)):
        for _ in range(amount):
            name = rng.choice(list(plans))
            x.append(terrain[rng.integers(len(terrain))] + build(plans[name]))
            y.append(good)
            names.append(name)
    return np.array(x), np.array(y, float), np.array(names)


def main():
    rows = list(csv.DictReader(open(HERE / 'natural.csv')))
    natural = np.array([[int(r[k]) for k in KINDS] for r in rows], float)
    # Whole 512-block squares are kept for testing: neighbors share most of their blocks.
    test = np.array([(int(r['x']) // 32 * 7 + int(r['z']) // 32 * 13 + ord(r['dim'])) % 4 == 0 for r in rows])
    x, y, _ = simulate(natural[~test], 6000)
    x, y = np.vstack([x, natural[~test]]), np.concatenate([y, np.zeros((~test).sum())])
    tx, ty, names = simulate(natural[test], 3000)

    logs = np.log1p(x)
    mean, spread = logs.mean(0), logs.std(0) + 1e-6
    params = [rng.normal(0, .5, (len(KINDS), HIDDEN)), np.zeros(HIDDEN), rng.normal(0, .5, HIDDEN), np.zeros(1)]
    m, v = [np.zeros_like(p) for p in params], [np.zeros_like(p) for p in params]

    def run(data):
        inputs = (np.log1p(data) - mean) / spread
        middle = np.tanh(inputs @ params[0] + params[1])
        return inputs, middle, 1 / (1 + np.exp(-(middle @ params[2] + params[3][0])))

    for step in range(1, 6001):
        pick = rng.integers(len(x), size=256)
        inputs, middle, out = run(x[pick])
        off = (out - y[pick]) / len(pick)
        back = np.outer(off, params[2]) * (1 - middle ** 2)
        grads = [inputs.T @ back + 1e-4 * params[0], back.sum(0), middle.T @ off + 1e-4 * params[2], np.array([off.sum()])]
        for i, g in enumerate(grads):
            m[i] = .9 * m[i] + .1 * g
            v[i] = .999 * v[i] + .001 * g * g
            params[i] -= .005 * (.1 if step > 4500 else 1) * m[i] / (1 - .9 ** step) / (np.sqrt(v[i] / (1 - .999 ** step)) + 1e-8)

    def share(data):
        return run(data)[2]

    print(f'{len(x)} examples, {(~test).sum()} natural areas; tested on {test.sum()} other natural areas and {len(tx)} other builds')
    for limit in (.5, .7, .9):
        print(f'sure {limit:.0%}: natural taken for a base {(share(natural[test]) >= limit).mean():.2%},',
              ', '.join(f'{n} {(share(tx[names == n]) >= limit).mean():.0%}' for n in [*BASES, *NOT_BASES]))
    print('surest natural areas:')
    for i in np.argsort(-share(natural))[:6]:
        print(f'  {share(natural[i:i + 1])[0]:.0%}', {k: int(n) for k, n in zip(KINDS, natural[i]) if n}, rows[i]['structures'])
    OUT.parent.mkdir(parents=True, exist_ok=True)
    layers = dict(kinds=KINDS, mean=mean, spread=spread, hidden=params[0].T, hiddenBias=params[1], out=params[2], outBias=params[3][0])
    OUT.write_text(json.dumps({k: np.round(a, 4).tolist() if not isinstance(a, list) else a for k, a in layers.items()}) + '\n')
    return share


if __name__ == '__main__':
    main()
