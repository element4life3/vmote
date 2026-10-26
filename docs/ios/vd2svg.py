"""Android vector drawables (background + foreground) -> one SVG, cropped to a viewBox.

Supports what VMote's launcher icons use: path (fillColor, fillType, fillAlpha), group
(translate, scale, pivot), clip-path, and aapt:attr linear/radial gradients.
Usage: vd2svg.py BACKGROUND.xml FOREGROUND.xml "x y w h" OUT.svg
"""
import sys
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
ids = [0]


def color(c):
    c = c.lstrip('#')
    if len(c) == 6:
        c = 'FF' + c
    a, r, g, b = int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), int(c[6:8], 16)
    return f'rgba({r},{g},{b},{a / 255:.4f})'


def gradient(g, defs):
    ids[0] += 1
    gid = f'g{ids[0]}'
    stops = ''.join(f'<stop offset="{i.get(A + "offset")}" stop-color="{color(i.get(A + "color"))}"/>' for i in g.findall('item'))
    if g.get(A + 'type') == 'radial':
        defs.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" cx="{g.get(A + "centerX")}" cy="{g.get(A + "centerY")}" r="{g.get(A + "gradientRadius")}">{stops}</radialGradient>')
    else:
        defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{g.get(A + "startX")}" y1="{g.get(A + "startY")}" x2="{g.get(A + "endX")}" y2="{g.get(A + "endY")}">{stops}</linearGradient>')
    return f'url(#{gid})'


def path(p, defs):
    fill = 'none'
    if p.get(A + 'fillColor'):
        fill = color(p.get(A + 'fillColor'))
    for attr in p.findall('{http://schemas.android.com/aapt}attr'):
        if attr.get('name') == 'android:fillColor':
            fill = gradient(attr.find('gradient'), defs)
    rule = 'evenodd' if p.get(A + 'fillType') == 'evenOdd' else 'nonzero'
    alpha = p.get(A + 'fillAlpha', '1')
    return f'<path d="{p.get(A + "pathData")}" fill="{fill}" fill-rule="{rule}" fill-opacity="{alpha}"/>'


def group(g, defs):
    tx, ty = float(g.get(A + 'translateX', 0)), float(g.get(A + 'translateY', 0))
    sx, sy = float(g.get(A + 'scaleX', 1)), float(g.get(A + 'scaleY', 1))
    px, py = float(g.get(A + 'pivotX', 0)), float(g.get(A + 'pivotY', 0))
    # Android: translate, then scale about the pivot.
    transform = f'translate({tx} {ty}) translate({px} {py}) scale({sx} {sy}) translate({-px} {-py})'
    clip = ''
    body = []
    for child in g:
        if child.tag == 'clip-path':
            ids[0] += 1
            cid = f'c{ids[0]}'
            defs.append(f'<clipPath id="{cid}"><path d="{child.get(A + "pathData")}"/></clipPath>')
            clip = f' clip-path="url(#{cid})"'
        else:
            body.append(node(child, defs))
    return f'<g transform="{transform}"><g{clip}>{"".join(body)}</g></g>'


def node(n, defs):
    if n.tag == 'path':
        return path(n, defs)
    if n.tag == 'group':
        return group(n, defs)
    return ''


def layer(file, defs):
    return ''.join(node(c, defs) for c in ET.parse(file).getroot())


bg, fg, box, out = sys.argv[1:]
defs = []
content = layer(bg, defs) + layer(fg, defs)
svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box}" width="1024" height="1024"><defs>{"".join(defs)}</defs>{content}</svg>'
open(out, 'w').write(svg)
