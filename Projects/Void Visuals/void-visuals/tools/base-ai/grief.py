"""Teaches the mod to tell a griefed base from a whole one.

Bases are built block by block in a box, whole or damaged, and measured the way GriefCheck.java measures the real
ones: only blocks that are clearly crafted ("made" in blocks.json) count as walls. Everything here is simulated.
"""
from multiprocessing import Pool

import numpy as np
from net import Net

SIZE = 49
# Shares are in thousandths, so that the logarithm in the network keeps small ones apart.
INPUTS = ['made', 'loose', 'edge', 'holes', 'fire', 'lava', 'water', 'items', 'containers']
rng = np.random.default_rng()


def amount(low, high):
    return round(np.exp(rng.uniform(np.log(low), np.log(high))))


def measure(made, open_):
    near = np.zeros(made.shape, int)
    for axis in range(3):
        for way in (1, -1):
            near += np.roll(made, way, axis)
    total = max(1, made.sum())
    return [made.sum(), *(1000 * n / total for n in ((made & (near <= 1)).sum(), (made & (near == 2)).sum(), (open_ & (near >= 4)).sum()))]


def base():
    """Rooms with crafted walls, floors and ceilings; some have only a few of them, dug into stone or open to the sky."""
    made, open_ = np.zeros((SIZE,) * 3, bool), np.zeros((SIZE,) * 3, bool)
    open_[:, rng.integers(20, 40):] = rng.random() < .5
    for _ in range(rng.integers(1, 7)):
        w, h, d = rng.integers(5, 18), rng.integers(4, 9), rng.integers(5, 18)
        x, y, z = rng.integers(2, SIZE - w - 2), rng.integers(8, 30), rng.integers(2, SIZE - d - 2)
        room = np.zeros_like(made)
        room[x:x + w, y:y + h, z:z + d] = True
        inside = np.zeros_like(made)
        inside[x + 1:x + w - 1, y + 1:y + h - 1, z + 1:z + d - 1] = True
        shell = room & ~inside
        for side in range(6):
            if rng.random() < .2:
                cut = [slice(None)] * 3
                cut[side // 2] = (x, y, z)[side // 2] if side % 2 == 0 else (x + w - 1, y + h - 1, z + d - 1)[side // 2]
                shell[tuple(cut)] = False
        # Stairs, slabs, logs and stone mixed in, which don't count as made.
        if rng.random() < .4:
            shell &= rng.random(made.shape) > rng.uniform(0, .25)
        made = (made & ~inside) | shell
        open_ = (open_ & ~shell) | inside
        for _ in range(rng.integers(1, 4)):
            a = rng.integers(x + 1, x + w - 1)
            made[a:a + rng.integers(1, 3), y + 1:y + 3, z] = False
            open_[a, y + 1:y + 3, z] = True
        # Pillars, shelves and other loose decoration.
        for _ in range(rng.integers(0, 8)):
            a, b, tall = rng.integers(x + 1, x + w - 1), rng.integers(z + 1, z + d - 1), rng.integers(1, h - 1)
            made[a, y + 1:y + 1 + tall, b] = True
            open_[a, y + 1:y + 1 + tall, b] = False
    return made, open_


def blast(made, open_, power):
    where = np.argwhere(made)
    center = where[rng.integers(len(where))]
    box = tuple(slice(max(0, c - 7), c + 8) for c in center)
    size = made[box].shape
    away = np.sqrt(sum((g - (c - b.start)) ** 2 for g, c, b in zip(np.ogrid[tuple(slice(n) for n in size)], center, box)))
    gone = away < power * rng.uniform(.6, 1.25, size)
    made, open_ = made.copy(), open_.copy()
    made[box] &= ~gone
    open_[box] |= gone
    return made, open_


def example(griefed):
    while True:
        made, open_ = base()
        if made.sum() > 40:
            break
    fire = lava = water = items = 0
    containers = amount(8, 300)
    if rng.random() < .35:
        water = amount(3, 400)
    if rng.random() < .1:
        lava = amount(1, 30)
    if rng.random() < .4:
        items = amount(1, 15)
    if not griefed:
        # A creeper hole, a hole dug in a wall or a fireplace isn't grief.
        if rng.random() < .15:
            made, open_ = blast(made, open_, 2)
        if rng.random() < .15:
            fire = amount(1, 6)
    else:
        way = rng.choice(['blown up', 'broken', 'burnt', 'flooded'], p=[.5, .25, .1, .15])
        if way == 'blown up':
            for _ in range(rng.integers(4, 30)):
                if made.any():
                    made, open_ = blast(made, open_, rng.uniform(2.5, 5.5))
        else:
            gone = made & (rng.random(made.shape) < rng.uniform(.15, .6))
            if way != 'flooded' or rng.random() < .5:
                made, open_ = made & ~gone, open_ | gone
        if way == 'burnt' or rng.random() < .2:
            fire = amount(5, 200)
        if way == 'flooded':
            lava = amount(60, 2000)
        elif rng.random() < .25:
            lava = amount(5, 500)
        if rng.random() < .3:
            water = max(water, amount(20, 1500))
        if rng.random() < .5:
            items = max(items, amount(5, 200))
        containers = round(containers * rng.uniform(.05, 1))
    return [*measure(made, open_), fire, lava, water, items, containers]


def examples(seed):
    global rng
    rng = np.random.default_rng(seed)
    return [example(i % 2) for i in range(500)]


def main():
    with Pool() as pool:
        x = np.array(sum(pool.map(examples, range(12)), []), float)
    y = np.arange(len(x)) % 2
    train = len(x) * 4 // 5
    net = Net(x[:train], y[:train, None].astype(float), hidden=8, seed=11, steps=5000)
    out, answer = net.run(x[train:])[:, 0], y[train:]
    for limit in (.5, .7):
        print(f'griefed at {limit:.0%}: whole bases {(out[answer == 0] >= limit).mean():.1%}, griefed bases {(out[answer == 1] >= limit).mean():.1%}')
    net.save('grief', INPUTS, ['griefed'])
    return net


if __name__ == '__main__':
    main()
