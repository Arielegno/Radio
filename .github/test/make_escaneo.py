"""Genera muestra_escaneo.docx: un Word que solo trae fotos de páginas (como un escaneo pegado en Word)."""
import io, textwrap
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import docx
from docx.shared import Inches

PAGES = [
    ("La anomia en Durkheim",
     "Durkheim llama anomia al estado de una sociedad en el que las normas se debilitan y dejan de orientar la conducta. "
     "Cuando las reglas pierden fuerza, las personas no saben qué esperar de los demás. Por eso la anomia aparece con más "
     "frecuencia en épocas de crisis económica, cuando cambian de golpe las condiciones de vida."),
    ("La solidaridad orgánica",
     "En las sociedades modernas la división del trabajo crea solidaridad orgánica: cada persona cumple una función distinta "
     "y depende de las demás. En cambio, en las sociedades tradicionales predomina la solidaridad mecánica, basada en la "
     "semejanza de creencias y costumbres."),
]

font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf", 34)
bold = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf", 46)
d = docx.Document()
for n, (title, body) in enumerate(PAGES, 1):
    im = Image.new("L", (1400, 1900), 246)
    dr = ImageDraw.Draw(im)
    dr.text((120, 140), title, font=bold, fill=20)
    y = 260
    for line in textwrap.wrap(body, 56):
        dr.text((120, y), line, font=font, fill=25)
        y += 54
    dr.text((680, 1780), str(n), font=font, fill=40)
    im = im.rotate(0.6, fillcolor=246).filter(ImageFilter.GaussianBlur(0.6))   # que parezca escaneado
    b = io.BytesIO(); im.save(b, "PNG"); b.seek(0)
    d.add_picture(b, width=Inches(6))
d.core_properties.title = ""
d.save("muestra_escaneo.docx")
