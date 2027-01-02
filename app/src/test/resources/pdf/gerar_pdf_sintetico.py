#!/usr/bin/env python3
"""
Gera um PDF de cifras que imita o modelo "100 cifras simplificadas para violão" (cabeçalho e rodapé
repetidos, índice, título grande, artista em vermelho, compositor, setas de batida, Tom, acordes em
vermelho sobre a letra em Courier, músicas em duas colunas, desenhos de acordes ao lado ou embaixo e
uma música que passa de uma página).

TODAS AS LETRAS, TÍTULOS E NOMES AQUI SÃO INVENTADOS (não são músicas de verdade).

Saídas (na mesma pasta deste arquivo):
  cifras_sinteticas.pdf            o PDF
  cifras_sinteticas_esperado.json  o que o conversor do Orfeu deve devolver para cada música

Uso: python3 gerar_pdf_sintetico.py   (precisa do reportlab)
"""
import json
import os

from reportlab.lib.colors import Color, black, white
from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas

AQUI = os.path.dirname(os.path.abspath(__file__))
VERMELHO = Color(0.80, 0.08, 0.10)
L, A = A4
CORPO = 8.0          # Courier 8: cada letra tem 4,8 pt
CW = CORPO * 0.6
PASSO = 9.6          # distância entre duas linhas da cifra
TOPO_CORPO = 684.0

# ---------------------------------------------------------------- músicas (inventadas)
# estrofe = lista de linhas; linha = (acordes, letra, italico); acordes = [(coluna, "Am"), ...] ou None

def l(letra, *acordes, it=False):
    return (list(acordes) if acordes else None, letra, it)

MUSICAS = [
    dict(
        titulo="LUA DE PAPEL", artista="DUO ESTRADA REAL", compositor="Tião Inventado / Zé Exemplo", tom="Am",
        layout="uma", diagramas=["Am", "G", "F", "E", "Dm", "C"], onde="direita",
        paginas=[[[  # página -> colunas -> estrofes
            [l("Recortei a lua num papel de pão", (0, "Am"), (26, "G")),
             l("Pendurei no teto do meu barracão", (4, "F"), (30, "E")),
             l("Quando a noite chega ela acende sim", (0, "Am"), (18, "G")),
             l("E clareia o canto que sobrou pra mim", (2, "F"), (28, "E"))],
            [l("Passa um trem de carga levando o sertão", (0, "Dm"), (22, "Am")),
             l("Cada vagão leva um pedaço do chão", (6, "E"), (31, "Am")),
             l("Fica só o apito lá no fim da serra", (0, "Dm")),
             l("Chamando quem mora longe dessa terra", (3, "G"), (24, "C"), (33, "E"))],
            [l("  Lua de papel, não me deixa assim", (2, "Am"), (17, "G"), it=True),
             l("  Brilha mais um pouco antes do fim", (4, "F"), (26, "E"), it=True),
             l("  Lua de papel no meu barracão", (2, "Am"), (25, "E"), (29, "Am"), it=True)],
        ]]],
    ),
    dict(
        titulo="ESTRADA DE CHÃO", artista="IRMÃS MOREIRA", compositor="Dona Exemplo", tom="C",
        layout="duas", diagramas=["C", "G", "Am", "F", "Dm", "E7"], onde="direita",
        paginas=[[
            [  # coluna da esquerda
                [l("Na poeira vermelha da estrada", (0, "C"), (22, "G")),
                 l("Vai ficando a marca do pneu", (0, "Am"), (21, "F")),
                 l("Cada curva guarda uma toada", (2, "C"), (25, "G")),
                 l("Que o vento do cerrado aprendeu", (0, "F"), (26, "C"))],
                [l("Porteira aberta, cachorro latindo", (0, "Dm"), (20, "G")),
                 l("Fogão de lenha já vai esquentar", (0, "C"), (28, "Am")),
                 l("O sol da tarde vem se despedindo", (0, "F"), (25, "G")),
                 l("E a lua cheia vem me visitar", (2, "C"))],
            ],
            [  # coluna da direita
                [l("Estrada de chão, me leva", (0, "F"), (18, "C")),
                 l("Pra casa da minha mãe", (0, "G"), (16, "Am")),
                 l("Estrada de chão, me espera", (0, "F"), (20, "C")),
                 l("Que eu volto antes do amanhã", (0, "E7"), (25, "Am"))],
                [l("Tem rede na varanda", (0, "Dm")),
                 l("Tem café no bule azul", (0, "G"), (19, "C")),
                 l("Estrada de chão vermelha", (0, "F"), (19, "C")),
                 l("Do norte até o sul", (0, "G"), (14, "C"))],
            ],
        ]],
    ),
    dict(
        titulo="SAUDADE NO RETRATO", artista="JOÃO PEDRA & TIÃO", compositor="Joca Exemplo", tom="G",
        layout="duas", diagramas=["G", "Am", "D", "Em", "Bm", "C"], onde="embaixo",
        paginas=[[
            [
                [l("Tem um retrato antigo na parede", (0, "G"), (24, "D")),
                 l("Com moldura de madeira e de ilusão", (0, "Em"), (30, "Bm")),
                 l("Quem olha não percebe a minha sede", (0, "C"), (28, "G")),
                 l("De ter de volta o tempo e o violão", (0, "Am"), (26, "D"))],
                [l("E toda vez que a chuva bate forte", (2, "G")),
                 l("Eu lembro da varanda e do seu riso", (0, "Em"), (22, "C")),
                 l("Era tão simples a nossa sorte", (0, "Am"), (24, "D"))],
            ],
            [
                [l("  Saudade no retrato", (2, "C"), (11, "D"), (17, "G"), it=True),
                 l("  Não sai com pano e nem sabão", (2, "Em"), (22, "Bm"), it=True),
                 l("  Saudade no retrato", (2, "C"), (11, "D"), it=True),
                 l("  Mora dentro do coração", (2, "G"), (22, "D"), (25, "G"), it=True)],
                [l("Fica aqui, fica agora", (0, "Am")),
                 l("Que a tarde já vai embora", (0, "D"), (20, "G"))],
            ],
        ]],
    ),
    dict(
        titulo="CORAÇÃO DE PORTEIRA", artista="ZÉ DA SERRA E CAMPEIRO", compositor="Tonho Exemplo / Bia Inventada", tom="D",
        layout="uma", diagramas=["D", "G/B", "A7(4)", "F#m", "Bm7", "A"], onde="direita",
        paginas=[
            [[
                [l("Meu coração é porteira de fazenda", (0, "D"), (25, "G/B")),
                 l("Range quando abre, range quando fecha", (0, "A7(4)"), (30, "D")),
                 l("Quem passa por ela sempre deixa prenda", (0, "F#m"), (26, "Bm7")),
                 l("Um laço de fita, uma flor, uma flecha", (0, "G"), (22, "A"))],
                [l("Já passou boiada, já passou tropeiro", (0, "D"), (17, "F#m")),
                 l("Já passou cigana lendo minha mão", (0, "Bm7"), (24, "G")),
                 l("Mas ninguém fechou o trinco por inteiro", (0, "D"), (31, "A")),
                 l("Fica sempre aberta essa minha paixão", (0, "G"), (20, "A7(4)"), (33, "D"))],
                [l("Coração de porteira", (0, "G"), (17, "A")),
                 l("Madeira de lei, dobradiça cansada", (0, "D"), (20, "Bm7")),
                 l("Coração de porteira", (0, "G"), (17, "A")),
                 l("Espera a morena que vem pela estrada", (0, "D"), (24, "A"), (35, "D"))],
            ]],
            [[  # continua na página seguinte (só cabeçalho e rodapé, sem título)
                [l("Quando ela chegar eu mando lavar", (0, "D"), (18, "F#m")),
                 l("A cerca, o curral e o meu paletó", (0, "Bm7"), (26, "G")),
                 l("E a porteira velha vai se aquietar", (0, "D"), (28, "A")),
                 l("Pela vez primeira não vai ficar só", (0, "G"), (23, "A7(4)"), (31, "D"))],
                [l("Coração de porteira", (0, "G"), (17, "A")),
                 l("Agora tem tranca, agora tem dona", (0, "D"), (23, "Bm7")),
                 l("Coração de porteira", (0, "G"), (17, "A")),
                 l("Que a saudade sozinha já não abandona", (0, "D"), (27, "A"), (35, "D"))],
            ]],
        ],
    ),
    dict(
        titulo="RIO QUE NÃO VOLTA", artista="MARIA DO SERTÃO", compositor="Exemplo da Silva", tom="Em",
        layout="uma", diagramas=["Em", "C", "G", "D"], onde="direita_mono", setas_texto=True, tom_com_espaco=True,
        paginas=[[[
            [l("O rio passa e não olha pra trás", (0, "Em"), (22, "C")),
             l("Leva folha seca, leva o meu cais", (0, "G"), (27, "D")),
             l("Eu fico na margem contando as horas", (0, "Em"), (24, "C")),
             l("Vendo a correnteza que vai embora", (0, "G"), (26, "D"))],
            [l("Rio que não volta, água que não para", (0, "C"), (19, "D")),
             l("Leva meu recado pra quem me deixou", (0, "G"), (22, "Em")),
             l("Rio que não volta, pedra que não sara", (0, "C"), (19, "D")),
             l("Diz que o sertanejo ainda não cansou", (0, "Em"))],
        ]]],
    ),
    dict(
        titulo="VIOLA NA VARANDA", artista="TRIO CANTO DO GALO", compositor="Galo Exemplo", tom="G",
        layout="uma", diagramas=["G", "D", "C", "Em", "D7"], onde="direita",
        paginas=[[[
            [l("Intro: G  D  C  G", )],
            [l("Pendurei a viola na varanda", (0, "G"), (26, "D")),
             l("Pro sereno afinar de madrugada", (0, "C"), (26, "G")),
             l("O galo canta antes da ciranda", (0, "Em"), (25, "C")),
             l("E o primeiro acorde vem do nada", (0, "D7"), (29, "G"), (33, "D"))],
            [l("Viola na varanda", (0, "C"), (14, "D")),
             l("Toca sozinha a moda", (0, "G"), (14, "Em")),
             l("Viola na varanda", (0, "C"), (14, "D")),
             l("Chamando a vizinhança toda", (0, "G"))],
        ]]],
    ),
]

INDICE_EXTRA = [("CHUVA NO TELHADO", "DUO ESTRADA REAL", 12), ("CAFÉ COM SAUDADE", "IRMÃS MOREIRA", 15)]


# ---------------------------------------------------------------- desenho

def cabecalho(c, pagina):
    c.setFillColor(VERMELHO)
    c.setFont("Helvetica-Bold", 13)
    c.drawCentredString(L / 2, 800, "100 CIFRAS DE EXEMPLO")
    c.setFillColor(black)
    c.setFont("Helvetica-Bold", 9.5)
    c.drawCentredString(L / 2, 788, "SIMPLIFICADAS PARA VIOLÃO")
    # logo
    c.setStrokeColor(black)
    c.rect(492, 780, 52, 28, stroke=1, fill=0)
    c.setFont("Helvetica-Bold", 9)
    c.drawString(497, 795, "100 CIFRAS")
    c.setFont("Helvetica", 4.5)
    c.drawString(499, 786, "DE EXEMPLO")
    c.setStrokeColor(VERMELHO)
    c.setLineWidth(1.6)
    c.line(30, 772, L - 30, 772)
    # rodapé
    c.setLineWidth(1)
    c.line(30, 48, L - 30, 48)
    c.setFillColor(VERMELHO)
    c.setFont("Helvetica-Bold", 10)
    c.drawCentredString(L / 2, 32, "100cifrasdeexemplo.com.br")
    c.rect(520, 28, 34, 14, stroke=0, fill=1)
    c.setFillColor(white)
    c.setFont("Helvetica-Bold", 9)
    c.drawCentredString(537, 32, str(pagina))
    c.setFillColor(black)
    c.setStrokeColor(black)


def setas(c, x, y, texto=False):
    if texto:
        c.setFillColor(VERMELHO)
        c.setFont("Symbol", 20)
        c.drawString(x, y - 6, "\u2193\u2191\u2193\u2191")
        c.setFillColor(black)
        return
    c.setStrokeColor(VERMELHO)
    c.setLineWidth(2.2)
    for i, baixo in enumerate([True, False, True, True]):
        xx = x + i * 14
        c.line(xx, y - 10, xx, y + 10)
        if baixo:
            c.line(xx - 4, y - 5, xx, y - 10); c.line(xx + 4, y - 5, xx, y - 10)
        else:
            c.line(xx - 4, y + 5, xx, y + 10); c.line(xx + 4, y + 5, xx, y + 10)
    c.setStrokeColor(black)


def diagrama(c, nome, x, y, mono=False):
    """Desenho de acorde: nome em cima, x/o, grade de 6 cordas x 4 casas, dedos em bolinhas vermelhas."""
    c.setFillColor(black)
    c.setFont("Courier-Bold" if mono else "Helvetica-Bold", 9)
    c.drawCentredString(x + 17, y + 14, nome)
    c.setFont("Helvetica", 6)
    c.drawString(x - 2, y + 4, "x")
    c.drawString(x + 5, y + 4, "o")
    c.drawString(x + 33, y + 4, "o")
    c.setLineWidth(0.6)
    for s in range(6):
        c.line(x + s * 7, y, x + s * 7, y - 40)
    for f in range(5):
        c.line(x, y - f * 10, x + 35, y - f * 10)
    for i, (s, f) in enumerate([(2, 1), (3, 2), (4, 2)]):
        cx, cy = x + s * 7, y - f * 10 + 5
        c.setFillColor(VERMELHO)
        c.circle(cx, cy, 3.2, stroke=0, fill=1)
        c.setFillColor(white)
        c.setFont("Helvetica", 4.5)
        c.drawCentredString(cx, cy - 1.5, str(i + 1))
    c.setFillColor(black)


def linha_de_acordes(acordes):
    s = ""
    for col, a in acordes:
        col = max(col, len(s) + 1 if s else 0)
        s = s.ljust(col) + a
    return s


def desenhar_corpo(c, colunas, xs, topo):
    y_fim = topo
    for coluna, x in zip(colunas, xs):
        y = topo
        for k, estrofe in enumerate(coluna):
            if k > 0:
                y -= PASSO  # linha em branco entre estrofes
            for acordes, letra, italico in estrofe:
                if acordes:
                    c.setFillColor(VERMELHO)
                    c.setFont("Courier-Bold", CORPO)
                    for col, a in acordes:
                        c.drawString(x + col * CW, y, a)
                    y -= PASSO
                eh_acordes = letra.startswith("Intro:")
                c.setFillColor(VERMELHO if eh_acordes else black)
                c.setFont("Courier-Oblique" if italico else "Courier", CORPO)
                c.drawString(x, y, letra)
                y -= PASSO
        y_fim = min(y_fim, y)
    c.setFillColor(black)
    return y_fim


def texto_esperado(m):
    partes = []
    for pagina in m["paginas"]:
        for coluna in pagina:
            estrofes = []
            for estrofe in coluna:
                ls = []
                for acordes, letra, _ in estrofe:
                    if acordes:
                        ls.append(linha_de_acordes(acordes))
                    ls.append(letra)
                estrofes.append("\n".join(ls))
            partes.append("\n\n".join(estrofes))
    return "\n\n".join(partes)


def main():
    c = canvas.Canvas(os.path.join(AQUI, "cifras_sinteticas.pdf"), pagesize=A4)
    c.setTitle("100 cifras de exemplo (inventadas)")
    # páginas: 1 índice; depois cada música (a 4ª ocupa duas)
    paginas_das_musicas = []
    p = 2
    for m in MUSICAS:
        paginas_das_musicas.append(p)
        p += len(m["paginas"])
    # ---- índice
    pagina = 1
    cabecalho(c, pagina)
    c.setFont("Helvetica-Bold", 16)
    c.drawCentredString(L / 2, 740, "ÍNDICE")
    c.setFont("Helvetica", 7)
    entradas = [(m["titulo"], m["artista"], paginas_das_musicas[i]) for i, m in enumerate(MUSICAS)] + INDICE_EXTRA
    y = 715
    for t, a, pg in sorted(entradas):
        esq = f"{t} - {a}"
        c.drawString(40, y, esq + " " + "." * (110 - len(esq)))
        c.drawRightString(555, y, f"{pg:02d}")
        y -= 9
    c.showPage()
    # ---- músicas
    esperado = []
    for i, m in enumerate(MUSICAS):
        for k, colunas in enumerate(m["paginas"]):
            pagina += 1
            cabecalho(c, pagina)
            topo = TOPO_CORPO
            if k == 0:
                c.setFont("Helvetica", 22)
                c.drawCentredString(L / 2, 740, m["titulo"])
                c.setFillColor(VERMELHO)
                c.setFont("Helvetica-Bold", 9)
                c.drawCentredString(L / 2, 727, m["artista"])
                c.setFillColor(black)
                c.setFont("Helvetica", 6.5)
                c.drawCentredString(L / 2, 718, f"(Compositor: {m['compositor']})")
                setas(c, 470, 728, texto=m.get("setas_texto", False))
                c.setFont("Courier", CORPO)
                rotulo = "Tom: " if m.get("tom_com_espaco") else "Tom:"
                c.drawString(50, 700, rotulo)
                c.setFillColor(VERMELHO)
                c.drawString(50 + len(rotulo) * CW, 700, m["tom"])
                c.setFillColor(black)
            else:
                topo = 740
            if m["layout"] == "duas":
                xs = [50, 260] if m["onde"] == "direita" else [50, 300]
            else:
                xs = [50]
            fim = desenhar_corpo(c, colunas, xs, topo)
            if k == 0:
                nomes = m["diagramas"]
                if m["onde"] == "embaixo":
                    for j, n in enumerate(nomes):
                        diagrama(c, n, 60 + j * 80, fim - 30)
                else:
                    for j, n in enumerate(nomes):
                        col, lin = j % 2, j // 2
                        diagrama(c, n, 470 + col * 50 if m["layout"] == "uma" else 480 + col * 48, 690 - lin * 75,
                                 mono=m["onde"] == "direita_mono")
            c.showPage()
        esperado.append(dict(titulo=m["titulo"], artista=m["artista"], tom=m["tom"], pagina=paginas_das_musicas[i],
                             texto=texto_esperado(m)))
    c.save()
    with open(os.path.join(AQUI, "cifras_sinteticas_esperado.json"), "w", encoding="utf-8") as f:
        json.dump(dict(paginas=pagina, musicas=esperado), f, ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
