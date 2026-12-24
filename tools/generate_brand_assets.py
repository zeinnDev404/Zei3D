#!/usr/bin/env python3
"""Generate Zei3D raster brand assets without external imaging dependencies."""
from pathlib import Path
import math, struct, zlib

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/res/drawable-nodpi"
OUT.mkdir(parents=True, exist_ok=True)

def png(path, w, h, pixel):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixel(x, y))
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">2I5B", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    data += chunk(b"IEND", b"")
    path.write_bytes(data)

def inside(x, y, poly):
    hit = False
    j = len(poly) - 1
    for i, (xi, yi) in enumerate(poly):
        xj, yj = poly[j]
        if ((yi > y) != (yj > y)) and x < (xj-xi)*(y-yi)/(yj-yi+1e-9)+xi:
            hit = not hit
        j = i
    return hit

# Distinct Z mark with a subtle extruded edge; all output is true PNG raster.
poly = [(150,170),(870,170),(870,300),(380,760),(870,760),(870,890),(150,890),(150,760),(640,300),(150,300)]
def foreground(x,y):
    if inside(x,y,[(v[0]+18,v[1]+18) for v in poly]):
        return (4,12,27,110)
    if inside(x,y,poly):
        if y < 300 or y > 760: return (239,245,255,255)
        return (66,145,255,255)
    return (0,0,0,0)
png(OUT/"zei3d_launcher_foreground.png",1024,1024,foreground)

def background(x,y):
    t=(x+y)/(2046)
    return (int(7+8*t), int(15+22*t), int(31+42*t), 255)
png(OUT/"zei3d_launcher_background.png",1024,1024,background)

def home(x,y):
    t=y/1919
    r=int(7+5*t); g=int(15+20*t); b=int(31+47*t)
    # fine diagonal drafting grid
    if (x+y*0.34)%120 < 2 or (x-y*0.34)%120 < 2:
        r+=5; g+=12; b+=20
    # abstract low-poly blue facets in the right half
    if inside(x,y,[(560,520),(1080,260),(1080,1380),(730,1180)]):
        r+=2; g+=8; b+=18
    if inside(x,y,[(740,980),(1080,760),(1080,1920),(430,1920)]):
        r+=3; g+=9; b+=20
    return (min(r,255),min(g,255),min(b,255),255)
png(OUT/"zei3d_home_background.png",1080,1920,home)
print("Generated Zei3D PNG launcher and home background assets.")
