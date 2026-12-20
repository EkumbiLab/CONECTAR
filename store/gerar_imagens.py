"""Gera o ícone (512x512) e o gráfico de destaque (1024x500) da Play Store.

Uso: python3 store/gerar_imagens.py   (precisa de: pip install cairocffi)
O desenho é o mesmo do ícone do app: dois balões de conversa que se sobrepõem.
"""
import math
import os

import cairocffi as cairo

AZUL = (0x1B / 255, 0x5F / 255, 0xD9 / 255)
AZUL_ESCURO = (0x12 / 255, 0x45 / 255, 0xA8 / 255)
AMARELO = (0xFF / 255, 0xC9 / 255, 0x3C / 255)
BRANCO = (1, 1, 1)
AQUI = os.path.dirname(os.path.abspath(__file__))


def balao(ctx, x, y, w, h, r, cauda_esq, cor):
    """Balão de conversa arredondado com cauda em baixo (esquerda ou direita)."""
    ctx.new_path()
    ctx.arc(x + w - r, y + r, r, -math.pi / 2, 0)
    ctx.arc(x + w - r, y + h - r, r, 0, math.pi / 2)
    if cauda_esq:
        ctx.line_to(x + w * 0.42, y + h)
        ctx.line_to(x + w * 0.18, y + h + h * 0.30)
        ctx.line_to(x + w * 0.20, y + h)
    else:
        ctx.line_to(x + w * 0.80, y + h)
        ctx.line_to(x + w * 0.82, y + h + h * 0.30)
        ctx.line_to(x + w * 0.58, y + h)
    ctx.arc(x + r, y + h - r, r, math.pi / 2, math.pi)
    ctx.arc(x + r, y + r, r, math.pi, 3 * math.pi / 2)
    ctx.close_path()
    ctx.set_source_rgb(*cor)
    ctx.fill()


def pontos(ctx, cx, cy, sep, raio, cor):
    ctx.set_source_rgb(*cor)
    for i in (-1, 0, 1):
        ctx.arc(cx + i * sep, cy, raio, 0, 2 * math.pi)
        ctx.fill()


def desenhar_simbolo(ctx, ox, oy, s):
    """Os dois balões numa caixa de lado s, a partir de (ox, oy)."""
    balao(ctx, ox + s * 0.02, oy + s * 0.05, s * 0.62, s * 0.44, s * 0.10, True, BRANCO)
    pontos(ctx, ox + s * 0.33, oy + s * 0.27, s * 0.11, s * 0.035, AZUL)
    balao(ctx, ox + s * 0.36, oy + s * 0.40, s * 0.60, s * 0.40, s * 0.10, False, AMARELO)
    pontos(ctx, ox + s * 0.66, oy + s * 0.60, s * 0.11, s * 0.035, AZUL_ESCURO)


def icone():
    tam = 512
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, tam, tam)
    ctx = cairo.Context(surf)
    grad = cairo.LinearGradient(0, 0, 0, tam)
    grad.add_color_stop_rgb(0, *AZUL)
    grad.add_color_stop_rgb(1, *AZUL_ESCURO)
    ctx.set_source(grad)
    ctx.paint()  # a Play Store arredonda os cantos sozinha
    desenhar_simbolo(ctx, tam * 0.15, tam * 0.15, tam * 0.70)
    destino = os.path.join(AQUI, "icone-512.png")
    surf.write_to_png(destino)
    return destino


def grafico_destaque():
    w, h = 1024, 500
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, w, h)
    ctx = cairo.Context(surf)
    grad = cairo.LinearGradient(0, 0, w, h)
    grad.add_color_stop_rgb(0, *AZUL)
    grad.add_color_stop_rgb(1, *AZUL_ESCURO)
    ctx.set_source(grad)
    ctx.paint()

    desenhar_simbolo(ctx, 80, 110, 280)

    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_source_rgb(*BRANCO)
    ctx.set_font_size(84)
    ctx.move_to(420, 230)
    ctx.show_text("Conectar")

    ctx.select_font_face("DejaVu Sans", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(34)
    ctx.move_to(424, 292)
    ctx.show_text("Converse com o mundo")
    ctx.move_to(424, 336)
    ctx.show_text("na sua língua")

    ctx.set_source_rgb(*AMARELO)
    ctx.set_font_size(24)
    ctx.move_to(424, 396)
    ctx.show_text("WhatsApp · Messenger · Telegram")

    destino = os.path.join(AQUI, "grafico-destaque-1024x500.png")
    surf.write_to_png(destino)
    return destino


if __name__ == "__main__":
    print(icone())
    print(grafico_destaque())
