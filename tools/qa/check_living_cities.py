"""Validate The Living Cities against the pre-0.18.1 atlas without a Minecraft install."""
import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'src/main/resources/marches'


def lines(name):
    return (DATA / name).read_text(encoding='utf8').splitlines()


def main():
    registry = (ROOT / 'docs/inn-tour.tsv').read_text(encoding='utf8').splitlines()
    cities = {row.split()[0] for row in registry[1:] if row.split()[3] == '1'}
    rows = lines('quarters.tsv')
    old, new, halls = rows[:1661], rows[1661:2655], rows[2655:]
    assert hashlib.sha256(('\n'.join(rows[:2655]) + '\n').encode()).hexdigest() == (
        'ebe068d1caa1fb9d4e9cf98bb78c0727eefe7121ad5e70c194725a16af8fc3e0')
    assert halls
    entries = {','.join(row.split()[1:4]) for name in ('residences.tsv', 'alcoves.tsv')
               for row in lines(name) if row and not row.startswith('#')}
    assert len({row.split()[1] for row in rows}) == len(rows)
    hall_rows = [row.split() for row in halls]
    hall_cells = {cell.split('=')[0] for row in hall_rows for cell in row[5:]}
    assert len({row[3] for row in hall_rows}) == len(halls)
    assert hall_cells.isdisjoint({row.split()[i] for row in rows for i in (1, 3)})
    assert cities - {row[0] for row in hall_rows} == {
        'annuminas', 'bree', 'dimrill_dale', 'fornost', 'tharbad'}
    directions = {'east': (1, 0), 'west': (-1, 0), 'north': (0, -1), 'south': (0, 1)}
    for row in halls:
        town, key, style, entry, repair, *cells = row.split()
        assert key in entries and style.startswith('hall_') and repair == '0'
        assert sum(c.endswith('/head') for c in cells) == sum(c.endswith('/foot') for c in cells) == 1
        assert any('=lantern' in c for c in cells)
        assert key != entry
        head = next(c for c in cells if c.endswith('/head'))
        foot = next(c for c in cells if c.endswith('/foot'))
        origin, bed = foot.split('=')
        x, y, z = map(int, origin.split(','))
        kind, facing, _ = bed.split('/')
        dx, dz = directions[facing]
        assert head == f'{x + dx},{y},{z + dz}={kind}/{facing}/head', key
    assert hashlib.sha256(('\n'.join(old) + '\n').encode()).hexdigest() == (
        '8a1514933264b1a8a22775c523d7c7efca844ebf3bac11d3e68586f9c5014919')
    prior = {row.split()[1]: row.split()[0] for row in old}
    occupied = {cell.split('=')[0] for row in old for cell in row.split()[5:]}
    seen = set()
    covered = {'bree', 'dimrill_dale'}
    details = lines('workshop_details.tsv')
    known = {row.split()[1]: row.split()[0] for row in rows}
    for row in new + details + halls:
        fields = row.split()
        if '=' in fields[1]:
            key, *cells = fields
            town = known[key]
            key = "detail:" + key
        else:
            town, key, style, entry, repair, *cells = fields
            assert key not in prior and repair in ('0', '1') and style.startswith(('city_', 'hall_')), key
            assert any(c.endswith('=' + style[5:]) for c in cells), key
            assert all(c.split('=')[0] != entry for c in cells), entry
        assert key not in seen and cells, key
        seen.add(key)
        covered.add(town)
        for cell in cells:
            pos, block = cell.split('=')
            assert pos not in occupied and block != 'air', cell
            occupied.add(pos)
    # A compact layout can reuse its own cells, never a neighbouring plan.
    main = {row[1]: row for row in hall_rows}
    alternate_keys = set()
    extra_cells = set()
    entrances = {row.split()[i] for row in rows for i in (1, 3)}
    for item in lines("hall_options.tsv"):
        fields = item.split()
        key = fields[1]
        assert key not in alternate_keys and main[key][:5] == fields[:5], key
        alternate_keys.add(key)
        own = {v.split('=')[0] for v in main[key][5:]}
        cells = fields[5:]
        assert len(cells) == len({v.split('=')[0] for v in cells}), key
        assert sum(v.endswith('=' + fields[2][5:]) for v in cells) == 1, key
        assert sum(v.endswith('/head') for v in cells) == sum(v.endswith('/foot') for v in cells) == 1
        assert any('=lantern' in v for v in cells)
        foot = next(v for v in cells if v.endswith('/foot'))
        xyz, bed = foot.split('=')
        x, y, z = map(int, xyz.split(','))
        kind, facing, _ = bed.split('/')
        dx, dz = directions[facing]
        assert f'{x + dx},{y},{z + dz}={kind}/{facing}/head' in cells, key
        for v in cells:
            point = v.split('=')[0]
            assert point not in entrances and point not in extra_cells, point
            assert point in own or point not in occupied, point
            extra_cells.add(point)
    assert len(alternate_keys) == 45
    print(f'PASS {len(alternate_keys)} compact layouts')
    assert covered == cities, covered ^ cities
    assert len(new) == 994 and len(details) == 88
    print(f'PASS {len(cities)} centers, {len(new)} interiors, {len(details)} workshops, {len(halls)} second-wave rooms')


if __name__ == '__main__':
    main()
