# Busca un elemento en el volcado de uiautomator por texto o descripción y muestra su centro.
# Con «--filas» lista el centro de las filas que se deslizan de lado (pestañas).
import re, sys, xml.etree.ElementTree as ET
path, q = sys.argv[1], sys.argv[2]
partial = len(sys.argv) > 3 and sys.argv[3] != ''
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)

def box(n):
    m = re.findall(r'\d+', n.get('bounds', ''))
    return tuple(map(int, m)) if len(m) == 4 else None

if q == '--filas':
    for n in root.iter('node'):
        b = box(n)
        if n.get('scrollable') == 'true' and b and b[2] - b[0] > 500 and 40 < b[3] - b[1] < 260:
            print((b[1] + b[3]) // 2)
    sys.exit(0)

for n in root.iter('node'):
    for k in ('content-desc', 'text'):
        v = n.get(k) or ''
        if v == q or (partial and q in v):
            b = box(n)
            # Fuera de la pantalla (una pestaña escondida en una fila que se desliza) no cuenta
            if b and b[2] - b[0] > 4 and b[3] - b[1] > 4:
                print((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
                sys.exit(0)
