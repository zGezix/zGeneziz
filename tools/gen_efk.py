# สร้าง arena_center.efkproj (Effekseer 1.80) — เอฟเฟกต์กลางสนามประลอง ธีมฟ้า-น้ำเงิน
def rng(c, mn=None, mx=None):
    mn = c if mn is None else mn; mx = c if mx is None else mx
    return f"<Center>{c}</Center><Max>{mx}</Max><Min>{mn}</Min>"
def v3(x, y, z):
    f = lambda t: rng(*t) if isinstance(t, tuple) else rng(t)
    return f"<X>{f(x)}</X><Y>{f(y)}</Y><Z>{f(z)}</Z>"
Z3 = v3(0, 0, 0)

def node(name, life, maxgen=1, gentime=0.01, offset=0, loc=None, locvel=None, rot=(0,0,0), rotvel=(0,0,0),
         scale_fixed=None, scale_pva=None, scale_vel=(0,0,0), scale_single=None, circle=None,
         tex="textures/glow.png", fade_in=0, fade_out=0, color=None, color_rand=None, billboard=0):
    s = f"<Node><IsRendered>True</IsRendered><Name>{name}</Name>"
    s += (f"<CommonValues><MaxGeneration><Value>{maxgen}</Value><Infinite>False</Infinite></MaxGeneration>"
          f"<Life>{rng(*life) if isinstance(life, tuple) else rng(life)}</Life>"
          f"<Generation><GenerationTime>{rng(gentime)}</GenerationTime><GenerationTimeOffset>{rng(offset)}</GenerationTimeOffset></Generation></CommonValues>")
    if locvel is None:
        x, y, z = loc or (0, 0, 0)
        s += f"<LocationValues><Type>0</Type><Fixed><Location><X>{x}</X><Y>{y}</Y><Z>{z}</Z></Location></Fixed></LocationValues>"
    else:
        s += f"<LocationValues><Type>1</Type><PVA><Location>{v3(*loc)}</Location><Velocity>{v3(*locvel)}</Velocity><Acceleration>{Z3}</Acceleration></PVA></LocationValues>"
    s += f"<RotationValues><Type>1</Type><PVA><Rotation>{v3(*rot)}</Rotation><Velocity>{v3(*rotvel)}</Velocity><Acceleration>{Z3}</Acceleration></PVA></RotationValues>"
    if scale_fixed:
        x, y, z = scale_fixed
        s += f"<ScalingValues><Type>0</Type><Fixed><Scale><X>{x}</X><Y>{y}</Y><Z>{z}</Z></Scale></Fixed></ScalingValues>"
    elif scale_pva:
        s += f"<ScalingValues><Type>1</Type><PVA><Scale>{v3(*scale_pva)}</Scale><Velocity>{v3(*scale_vel)}</Velocity><Acceleration>{Z3}</Acceleration></PVA></ScalingValues>"
    elif scale_single:
        s += f"<ScalingValues><Type>3</Type><SinglePVA><Scale>{rng(*scale_single)}</Scale></SinglePVA></ScalingValues>"
    if circle:
        rc, rmn, rmx = circle
        s += (f"<GenerationLocationValues><Type>3</Type><Circle><AxisDirection>1</AxisDirection><Radius>{rng(rc, rmn, rmx)}</Radius>"
              f"<AngleStart>{rng(0)}</AngleStart><AngleEnd>{rng(360)}</AngleEnd><Type>0</Type></Circle></GenerationLocationValues>")
    s += f"<RendererCommonValues><ColorTexture>{tex}</ColorTexture><AlphaBlend>2</AlphaBlend><ZWrite>False</ZWrite>"
    if fade_in: s += f"<FadeInType>1</FadeInType><FadeIn><Frame>{fade_in}</Frame></FadeIn>"
    if fade_out: s += f"<FadeOutType>1</FadeOutType><FadeOut><Frame>{fade_out}</Frame></FadeOut>"
    s += "</RendererCommonValues><DrawingValues><Type>2</Type>"
    if color_rand:
        r, g, b, a = color_rand
        s += f"<ColorAll><Type>1</Type><Random><R>{rng(*r)}</R><G>{rng(*g)}</G><B>{rng(*b)}</B><A>{rng(*a)}</A></Random></ColorAll>"
    else:
        r, g, b, a = color
        s += f"<ColorAll><Type>0</Type><Fixed><R>{r}</R><G>{g}</G><B>{b}</B><A>{a}</A></Fixed></ColorAll>"
    s += f"<Sprite><Billboard>{billboard}</Billboard></Sprite></DrawingValues><Children/></Node>"
    return s

FLAT = (90, 0, 0)
L = 300  # 5 วินาที (60fps) — mod เล่นซ้ำทุก 4.5 วินาทีให้ต่อเนื่อง
nodes = [
    # แสงพื้น
    node("FloorGlow", L, loc=(0, 0.04, 0), rot=FLAT, scale_fixed=(9, 9, 1), tex="textures/glow.png",
         fade_in=20, fade_out=30, color=(30, 110, 255, 130), billboard=2),
    # วงเวทย์นอก หมุนช้า
    node("RuneCircle", L, loc=(0, 0.06, 0), rot=FLAT, rotvel=(0, 0, 0.35), scale_fixed=(7, 7, 1),
         tex="textures/rune_circle.png", fade_in=15, fade_out=25, color=(79, 195, 247, 230), billboard=2),
    # วงเวทย์ใน (ดาวหกแฉก) หมุนสวน
    node("Hexagram", L, loc=(0, 0.08, 0), rot=FLAT, rotvel=(0, 0, -0.7), scale_fixed=(4.2, 4.2, 1),
         tex="textures/hexagram.png", fade_in=15, fade_out=25, color=(184, 236, 255, 235), billboard=2),
    # คลื่นกระแทก 2 ลูก
    node("Shockwave", 45, loc=(0, 0.1, 0), rot=FLAT, scale_pva=(0.6, 0.6, 1), scale_vel=(0.22, 0.22, 0),
         tex="textures/ring_soft.png", fade_out=35, color=(170, 235, 255, 255), billboard=2),
    node("Shockwave2", 50, offset=12, loc=(0, 0.12, 0), rot=FLAT, scale_pva=(0.4, 0.4, 1), scale_vel=(0.16, 0.16, 0),
         tex="textures/ring_soft.png", fade_out=40, color=(60, 140, 255, 220), billboard=2),
    # เสาแสง
    node("PillarOuter", L, loc=(0, 6, 0), scale_fixed=(2.4, 12, 1), tex="textures/beam.png",
         fade_in=20, fade_out=30, color=(50, 140, 255, 140), billboard=3),
    node("PillarCore", L, loc=(0, 6, 0), scale_fixed=(0.7, 12, 1), tex="textures/beam.png",
         fade_in=20, fade_out=30, color=(200, 245, 255, 220), billboard=3),
    # ประกายลอยขึ้น
    node("RisingSparks", (90, 70, 110), maxgen=170, gentime=1.6, loc=(0, 0.1, 0),
         locvel=(0, (0.055, 0.03, 0.08), 0), circle=(1.8, 0.3, 3.4), scale_single=(0.18, 0.1, 0.26),
         tex="textures/glow.png", fade_in=5, fade_out=30,
         color_rand=((100, 60, 140), (210, 180, 240), (255, 255, 255), (230, 200, 255)), billboard=0),
    # ประกายเพชรวิบวับ
    node("Sparkles", (50, 40, 60), maxgen=55, gentime=5, loc=(0, (2.2, 0.4, 4.0), 0), locvel=(0, (0.01, 0, 0.02), 0),
         rot=(0, 0, (180, 0, 360)), rotvel=(0, 0, (0, -4, 4)), circle=(2.4, 1.0, 3.6), scale_single=(0.3, 0.2, 0.42),
         tex="textures/sparkle.png", fade_in=6, fade_out=20,
         color_rand=((200, 160, 240), (240, 220, 255), (255, 255, 255), (240, 200, 255)), billboard=0),
]
doc = ('<?xml version="1.0" encoding="utf-8"?>\n<EffekseerProject><Root><IsRendered>True</IsRendered><Name>Root</Name><Children>'
       + "".join(nodes) + f'</Children></Root><ToolVersion>1.80</ToolVersion><Version>3</Version><StartFrame>0</StartFrame><EndFrame>{L}</EndFrame><IsLoop>False</IsLoop></EffekseerProject>')
open("effeks/arena_center.efkproj", "w", encoding="utf-8").write(doc)
import xml.dom.minidom; xml.dom.minidom.parseString(doc.encode()); print("valid XML", len(doc))

# ---------------- combo_burst.efkproj : คลื่นพลังระเบิด (Counter Burst) ----------------
CB = 45
burst = [
    node("Flash", 12, loc=(0, 1.0, 0), scale_pva=(1.2, 1.2, 1), scale_vel=(0.28, 0.28, 0), tex="textures/glow.png",
         fade_out=10, color=(235, 250, 255, 255), billboard=0),
    node("GroundShock", 28, loc=(0, 0.06, 0), rot=FLAT, scale_pva=(0.6, 0.6, 1), scale_vel=(0.45, 0.45, 0),
         tex="textures/ring_soft.png", fade_out=22, color=(120, 210, 255, 255), billboard=2),
    node("GroundShock2", 30, offset=4, loc=(0, 0.08, 0), rot=FLAT, scale_pva=(0.4, 0.4, 1), scale_vel=(0.32, 0.32, 0),
         tex="textures/ring_soft.png", fade_out=24, color=(60, 140, 255, 230), billboard=2),
    node("AirShock", 22, loc=(0, 1.0, 0), scale_pva=(0.4, 0.4, 1), scale_vel=(0.36, 0.36, 0),
         tex="textures/ring_soft.png", fade_out=18, color=(210, 245, 255, 255), billboard=0),
    node("Starburst", 18, loc=(0, 0.1, 0), rot=(90, 0, (0, 0, 360)), scale_pva=(1.5, 1.5, 1), scale_vel=(0.42, 0.42, 0),
         tex="textures/starburst.png", fade_out=14, color=(180, 235, 255, 235), billboard=2),
    node("Sparks", (28, 20, 36), maxgen=60, gentime=0.2, loc=(0, (1.0, 0.6, 1.4), 0),
         locvel=((0, -0.25, 0.25), (0.08, 0.0, 0.2), (0, -0.25, 0.25)), scale_single=(0.2, 0.12, 0.3),
         tex="textures/glow.png", fade_out=16, color_rand=((120, 90, 200), (220, 200, 255), (255, 255, 255), (255, 220, 255)), billboard=0),
    node("Shards", (26, 20, 32), maxgen=24, gentime=0.3, loc=(0, 1.0, 0),
         locvel=((0, -0.3, 0.3), (0.1, 0.0, 0.22), (0, -0.3, 0.3)), rot=(0, 0, (180, 0, 360)), rotvel=(0, 0, (0, -12, 12)),
         scale_single=(0.35, 0.25, 0.5), tex="textures/sparkle.png", fade_out=14,
         color_rand=((200, 170, 255), (240, 225, 255), (255, 255, 255), (255, 230, 255)), billboard=0),
]
doc2 = ('<?xml version="1.0" encoding="utf-8"?>\n<EffekseerProject><Root><IsRendered>True</IsRendered><Name>Root</Name><Children>'
        + "".join(burst) + f'</Children></Root><ToolVersion>1.80</ToolVersion><Version>3</Version><StartFrame>0</StartFrame><EndFrame>{CB}</EndFrame><IsLoop>False</IsLoop></EffekseerProject>')
open("effeks/combo_burst.efkproj", "w", encoding="utf-8").write(doc2)
xml.dom.minidom.parseString(doc2.encode()); print("combo_burst valid", len(doc2))
