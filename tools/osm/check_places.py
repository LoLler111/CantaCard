# Confronta il nuovo places.txt con quello pubblicato: scrive il riepilogo per la pull request ed
# esce con errore se il calo è sospetto (estrazione fallita o vandalismo su OSM), così la PR non
# viene aperta. Uso: python check_places.py vecchio.txt nuovo.txt riepilogo.md
import collections, sys

MAX_TOTAL_DROP = 0.10   # al massimo -10% di negozi in tutto
MAX_CHAIN_DROP = 0.30   # al massimo -30% per una catena con almeno MIN_CHAIN negozi
MIN_CHAIN = 50


def read(path):
    counts, version = collections.Counter(), None
    try:
        with open(path, encoding='utf-8') as f:
            for i, line in enumerate(f):
                if i == 0 and line.startswith('# cantacard-places'):
                    version = line.split()[3] if len(line.split()) > 3 else None
                    continue
                if line.strip() and not line.startswith('#'):
                    counts[line.split(' ', 1)[0]] += 1
    except FileNotFoundError:
        return None, None
    return counts, version


old, old_version = read(sys.argv[1])
new, new_version = read(sys.argv[2])
out, problems = [], []
total_new = sum(new.values())
if old is None:
    out.append(f'Primo file delle posizioni: **{total_new} negozi** in {len(new)} catene (dati del {new_version}).')
else:
    total_old = sum(old.values())
    diff = total_new - total_old
    out.append(f'Negozi: {total_old} → **{total_new}** ({diff:+d}), dati del {old_version} → {new_version}.\n')
    out.append('| Catena | Prima | Ora | Differenza |')
    out.append('|---|---:|---:|---:|')
    for chain in sorted(set(old) | set(new), key=lambda c: -(abs(new[c] - old[c]))):
        if new[chain] != old[chain]:
            out.append(f'| {chain} | {old[chain]} | {new[chain]} | {new[chain] - old[chain]:+d} |')
        if old[chain] >= MIN_CHAIN and new[chain] < old[chain] * (1 - MAX_CHAIN_DROP):
            problems.append(f'{chain}: {old[chain]} → {new[chain]}')
    if total_old and total_new < total_old * (1 - MAX_TOTAL_DROP):
        problems.append(f'totale: {total_old} → {total_new}')
if total_new < 1000:
    problems.append(f'solo {total_new} negozi')
if problems:
    out.append('\n**Calo sospetto, file non pubblicato:** ' + '; '.join(problems))
open(sys.argv[3], 'w', encoding='utf-8').write('\n'.join(out) + '\n')
print('\n'.join(out))
sys.exit(1 if problems else 0)
