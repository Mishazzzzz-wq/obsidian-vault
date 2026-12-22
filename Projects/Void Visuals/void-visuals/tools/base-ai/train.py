"""Trains the two small neural networks of Base Hunter and writes them into the mod.

    python3 train.py        (needs numpy, takes about a minute)

- base.json: how many blocks of each kind are in the 5x5 chunks around a place -> how sure it is of a base, and of
  each type of base. See this file.
- grief.json: how the blocks close to the middle of a base look -> how sure it is that the base was griefed. See grief.py.

What it learns from:

- natural.csv holds real counts from untouched terrain (villages, mansions, strongholds, trial chambers, bastions,
  end cities, mineshafts ...). None of these are bases. The kinds are defined in the mod's blocks.json.
- Player builds are simulated: nobody has a big list of real bases, so `BASES` and `NOT_BASES` below describe them.
  Change those to teach it something else.
"""
import csv, pathlib
import numpy as np
import grief
from net import Net

HERE = pathlib.Path(__file__).parent
KINDS = ['redstone', 'hoppers', 'games', 'storage', 'shulkers', 'workshop', 'beds', 'farms', 'show', 'rare', 'spawners', 'bells', 'villagers']
ANSWERS = ['base', 'smp', 'media', 'farm', 'stash']
rng = np.random.default_rng(7)

# kind: (chance to be there at all, low, high); amounts in between are spread evenly on a log scale.
# Ender chests, observers, anvils and the like count as "rare" on top; build() adds shulker boxes and part of the redstone.
BASES = {
    'villager base': ('smp', dict(villagers=(1, 2, 60), beds=(.9, 1, 40), storage=(1, 8, 200), workshop=(1, 5, 80), farms=(.8, 20, 500), hoppers=(.5, 1, 30), redstone=(.4, 1, 40), show=(.7, 5, 200), rare=(.9, 1, 12), bells=(.3, 1, 3), shulkers=(.3, 1, 20))),
    'house': ('smp', dict(storage=(1, 12, 150), beds=(1, 1, 6), villagers=(.2, 1, 10), workshop=(1, 5, 40), farms=(.8, 30, 500), hoppers=(.5, 1, 15), redstone=(.4, 1, 30), show=(.8, 5, 200), rare=(1, 2, 12), shulkers=(.4, 1, 20))),
    'gambling base': ('media', dict(games=(1, 10, 400), redstone=(1, 15, 500), hoppers=(.9, 4, 120), show=(1, 60, 3000), storage=(1, 5, 150), shulkers=(.5, 1, 60), workshop=(.5, 1, 15), beds=(.4, 1, 4), rare=(.8, 1, 20))),
    'media base': ('media', dict(show=(1, 500, 8000), games=(.7, 3, 80), redstone=(.7, 5, 150), hoppers=(.6, 2, 40), storage=(1, 10, 200), shulkers=(.7, 1, 100), workshop=(.8, 2, 25), beds=(.5, 1, 6), rare=(1, 3, 40))),
    'automatic farm': ('farm', dict(hoppers=(1, 8, 250), redstone=(.95, 12, 500), storage=(1, 6, 120), farms=(.6, 50, 2000), games=(.4, 1, 60), show=(.6, 10, 500), workshop=(.5, 1, 20), rare=(.9, 2, 60))),
    'spawner farm': ('farm', dict(spawners=(1, 8, 300), hoppers=(.9, 4, 150), storage=(1, 6, 150), redstone=(.4, 2, 60), show=(.4, 5, 200), workshop=(.4, 1, 10), rare=(.5, 1, 6))),
    'chest stash': ('stash', dict(storage=(1, 40, 500), shulkers=(.5, 1, 60), hoppers=(.2, 1, 5), workshop=(.4, 1, 4), rare=(.6, 1, 6))),
    'shulker stash': ('stash', dict(shulkers=(1, 8, 500), storage=(.8, 2, 200), workshop=(.4, 1, 4), rare=(.6, 1, 6))),
}
NOT_BASES = {
    'shelter': dict(storage=(.8, 1, 7), workshop=(1, 1, 5), beds=(.7, 1, 2), farms=(.3, 1, 40), show=(.2, 1, 10), rare=(.3, 1, 2)),
    'emptied base': dict(storage=(.6, 1, 6), hoppers=(.3, 1, 4), workshop=(.7, 1, 10), beds=(.4, 1, 3), redstone=(.5, 1, 30), farms=(.4, 5, 200), show=(.6, 5, 200), rare=(.5, 1, 4)),
    'railway or road': dict(storage=(.3, 1, 3), redstone=(1, 10, 400), show=(.5, 10, 400), rare=(.3, 1, 5)),
    'field': dict(storage=(.4, 1, 3), workshop=(.4, 1, 3), farms=(1, 50, 1500)),
    'drop spot': dict(storage=(1, 1, 6), rare=(.9, 1, 5)),
    'nothing': {},
}


def build(plan, drop=False):
    counts = dict.fromkeys(KINDS, 0)
    for kind, (chance, low, high) in plan.items():
        if rng.random() < chance:
            counts[kind] = round(np.exp(rng.uniform(np.log(low), np.log(high))))
    if drop:
        # Real bases rarely have everything a plan lists. The first kind is what makes it that type.
        for kind in [*plan][1:]:
            if rng.random() < (.4 if kind == 'rare' else .1):
                counts[kind] = 0
    counts['rare'] += counts['shulkers'] + round(counts['redstone'] * max(0, rng.uniform(-.3, .5)))
    return np.array([counts[k] for k in KINDS], float)


def simulate(terrain, amount):
    """Player builds placed in random natural areas. Every fourth base has something of a second type."""
    x, y, names = [], [], []
    for _ in range(amount):
        name = rng.choice(list(BASES))
        kind, plan = BASES[name]
        counts, types = build(plan, drop=True), {kind}
        if rng.random() < .25:
            other = BASES[rng.choice(list(BASES))]
            counts, types = counts + build(other[1], drop=True), types | {other[0]}
            name = 'two types'
        x.append(terrain[rng.integers(len(terrain))] + counts)
        y.append([1] + [t in types for t in ANSWERS[1:]])
        names.append(name)
    for _ in range(amount):
        names.append(rng.choice(list(NOT_BASES)))
        x.append(terrain[rng.integers(len(terrain))] + build(NOT_BASES[names[-1]]))
        y.append([0] * len(ANSWERS))
    return np.array(x), np.array(y, float), np.array(names)


def main():
    rows = list(csv.DictReader(open(HERE / 'natural.csv')))
    natural = np.array([[int(r[k]) for k in KINDS] for r in rows], float)
    # Whole 512-block squares are kept for testing: neighbors share most of their blocks.
    test = np.array([(int(r['x']) // 32 * 7 + int(r['z']) // 32 * 13 + ord(r['dim'])) % 4 == 0 for r in rows])
    x, y, _ = simulate(natural[~test], 9000)
    x, y = np.vstack([x, natural[~test]]), np.vstack([y, np.zeros(((~test).sum(), len(ANSWERS)))])
    tx, ty, names = simulate(natural[test], 4000)
    net = Net(x, y, hidden=16, seed=7)
    out = net.run(tx)

    # The mod goes by the highest answer: whoever is sure of a type is sure of a base.
    print(f'{len(x)} examples, {(~test).sum()} natural areas; tested on {test.sum()} other natural areas and {len(tx)} other builds')
    for limit in (.5, .8, .9):
        print(f'sure {limit:.0%}: natural taken for a base {(net.run(natural[test]).max(1) >= limit).mean():.2%},',
              ', '.join(f'{n} {(out[names == n].max(1) >= limit).mean():.0%}' for n in [*BASES, 'two types', *NOT_BASES]))
    print('types at 80%:')
    for i, answer in enumerate(ANSWERS[1:], 1):
        print(f'  {answer}:', ', '.join(f'{n} {(out[names == n, i] >= .8).mean():.0%}' for n in [*BASES, *NOT_BASES]))
    print('surest natural areas:')
    sure = net.run(natural).max(1)
    for i in np.argsort(-sure)[:6]:
        print(f'  {sure[i]:.0%}', {k: int(n) for k, n in zip(KINDS, natural[i]) if n}, rows[i]['structures'])
    net.save('base', KINDS, ANSWERS)
    return net


if __name__ == '__main__':
    main()
    grief.main()
