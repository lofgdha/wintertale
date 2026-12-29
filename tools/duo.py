"""Plays the mod with two real clients on a real server: a fight between players, then the snowmen. Leaves pictures in shots/."""
import os,re,socket,struct,subprocess,time
NAMES=('Petya','Masha'); LOG='server.log'; T0=time.time(); shots=0
def log(*a): print(f'[{time.time()-T0:5.0f}]',*a,flush=True)
def text(): return open(LOG,errors='replace').read() if os.path.exists(LOG) else ''
class Rcon:
    def __init__(s): s.s=socket.create_connection(('127.0.0.1',25575),10); s.send(3,'test')
    def send(s,kind,body):
        d=struct.pack('<ii',7,kind)+body.encode()+b'\0\0'; s.s.sendall(struct.pack('<i',len(d))+d); n=struct.unpack('<i',s.read(4))[0]; return s.read(n)[8:-2].decode(errors='replace')
    def read(s,n):
        b=b''
        while len(b)<n:
            c=s.s.recv(n-len(b))
            if not c: raise OSError('rcon closed')
            b+=c
        return b
    def __call__(s,c): r=s.send(2,c); log('>',c,'|',r[:300]); return r
def x(i,*a): return subprocess.run(['xdotool',*map(str,a)],env={**os.environ,'DISPLAY':f':{11+i}'},capture_output=True,text=True).stdout.strip()
def focus(i): w=x(i,'search','--name','Minecraft').split(); w and x(i,'windowfocus',w[-1])
def shoot(name=None):
    global shots; shots+=1
    for i in(0,1): subprocess.run(['import','-window','root','-quality','82',f'shots/{name or "t%03d"%shots}_{NAMES[i]}.jpg'],env={**os.environ,'DISPLAY':f':{11+i}'})
def wait(cond,limit):
    end=time.time()+limit
    while time.time()<end:
        if cond(): return True
        time.sleep(1)
    return False
def hold(on):
    for i in(0,1): x(i,'mousedown' if on else 'mouseup',3)
def strafe(k):
    for i in(0,1): x(i,'keyup','a','keyup','d','keydown','ad'[(k+i)%2])
if not wait(lambda:all(f'{n} joined the game' in text() for n in NAMES),420): log('FAIL players did not join'); shoot('nojoin'); raise SystemExit(1)
time.sleep(12); r=Rcon(); r('function duo:build')
def gather():
    r('tp Petya 0.5 101 3.2 180 20'); r('tp Masha 3.2 101 0.5 90 20'); time.sleep(2)
    for i in(0,1): focus(i)
if os.environ.get('ONLY')=='build':
    # Three balls are rolled by hand, stacked and dressed; the snowman wakes up, greets, guards at night and is taken apart.
    for c in('setblock 0 101 0 minecraft:air','fill 9 101 4 9 104 4 minecraft:air','fill -17 101 -15 -7 104 -5 minecraft:air','fill -14 101 9 -11 102 9 minecraft:air','fill 12 101 -14 15 101 -11 minecraft:air','time set 6000'): r(c)
    # Skaters first: take hands, then spin.
    def at(n): return [float(v) for v in re.findall(r'(-?[\d.]+)d',r(f'data get entity {n} Pos'))]
    for n in NAMES: r(f'item replace entity {n} armor.feet with wintertale:skates')
    r('tp Petya 0 101 0 0 12'); r('tp Masha 0 101 1.4 180 12'); time.sleep(2)
    for i in(0,1): focus(i); x(i,'click',2)
    x(0,'click',3); time.sleep(1); x(1,'key','F5'); r('tp Petya 0 101 0 0 12'); r('tp Masha 0 101 1.2 180 12'); time.sleep(.8); shoot('spin_before'); x(0,'click',3); time.sleep(.3); x(0,'key','F5'); path=[]
    for k in range(8): path.append(at('Petya')[::2]); time.sleep(.2); shoot('spin%d'%k)
    log('SPIN',[[round(v,2) for v in p] for p in path]); time.sleep(2.5); shoot('spin_after')
    for i in(0,1): x(i,'key','F5'); x(i,'key','F5')
    r('item replace entity Petya armor.feet with minecraft:air'); r('item replace entity Masha armor.feet with minecraft:air')
    def lumps(): return re.findall(r'(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d',r('execute as @e[type=wintertale:snow_lump] run data get entity @s Pos'))
    r('give Petya minecraft:snowball 8'); r('tp Petya -20 101 0.5 -90 50'); r('tp Masha -20 101 6 -90 10'); time.sleep(2)
    for i in(0,1): focus(i); x(i,'click',2)
    time.sleep(.5); x(0,'keydown','shift'); time.sleep(.6); x(0,'click',3); time.sleep(.5); x(0,'keyup','shift'); time.sleep(.5); shoot('lump_new'); log('lumps',lumps())
    # Petya alone, then both together: how far must it roll?
    def size(): m=re.findall(r'([\d.]+)f',r('data get entity @e[type=wintertale:snow_lump,limit=1,sort=nearest] size')); return float(m[-1]) if m else 0
    r('tp Petya -20.5 101 0.5 -90 25'); time.sleep(.5); x(0,'keydown','w'); a=size(); t=time.time()
    for k in range(6): time.sleep(.45); k in(1,4) and shoot('roll%d'%k)
    x(0,'keyup','w'); log('alone',round(a,2),'->',round(size(),2),'in',round(time.time()-t,1),lumps())
    q=lumps()[0]; px,pz=float(q[0]),float(q[2]); r(f'tp Petya {px-.95:.2f} 101 {pz+.2:.2f} -90 25'); r(f'tp Masha {px-.95:.2f} 101 {pz-.5:.2f} -90 25'); time.sleep(.6); a=size(); t=time.time()
    for i in(0,1): x(i,'keydown','w')
    for k in range(6): time.sleep(.45); k in(1,4) and shoot('together%d'%k)
    for i in(0,1): x(i,'keyup','w')
    log('together',round(a,2),'->',round(size(),2),'in',round(time.time()-t,1),lumps())
    # The rest of the balls are given grown, only the last blocks are rolled.
    r('kill @e[type=wintertale:snow_lump]'); time.sleep(.5); r('summon wintertale:snow_lump 0 101 0.5 {size:1.0f}'); r('summon wintertale:snow_lump -3 101 0.5 {size:1.0f}'); r('tp Petya -5 101 0.5 -90 20'); r('tp Masha 2 101 4.5 145 15'); time.sleep(1); shoot('two_balls')
    def push(name):
        x(0,'keydown','w')
        for k in range(12):
            time.sleep(.3)
            if k==5: shoot(name)
        x(0,'keyup','w')
    push('meeting'); r('execute if entity @e[type=wintertale:snow_friend] run say PASS two balls made a snowman'); shoot('two_stacked')
    r('execute at @e[type=wintertale:snow_friend,limit=1] run summon wintertale:snow_lump ~-3 101 ~ {size:0.9f}'); r('execute at @e[type=wintertale:snow_friend,limit=1] run tp Petya ~-5 101 ~ -90 20'); time.sleep(1); push('head'); r('execute as @e[type=wintertale:snow_friend] if data entity @s {balls:3} run say PASS head is on'); shoot('bare')
    def use(item):
        r('execute at @e[type=wintertale:snow_friend,limit=1] run tp Petya ~-2 101 ~ -90 12'); r(f'item replace entity Petya hotbar.0 with minecraft:{item}'); time.sleep(.5); x(0,'click',3); time.sleep(.5)
    for item in('coal','carrot','red_wool','bucket'): use(item)
    shoot('dressed'); use('stick'); shoot('alive0')
    for k in range(4): time.sleep(.4); shoot('alive%d'%(k+1))
    log(r('data get entity @e[type=wintertale:snow_friend,limit=1] parts')); r('item replace entity Petya hotbar.0 with minecraft:name_tag[minecraft:custom_name="Olaf"]'.replace('Olaf','Морковкин')); time.sleep(.4); x(0,'click',3); time.sleep(.5)
    r('clear Petya'); time.sleep(2.5); x(0,'click',3)
    for k in range(3): time.sleep(.5); shoot('cheer%d'%k)
    # A zombie comes at night.
    r('difficulty easy'); r('time set 18000'); r('gamemode creative @a'); time.sleep(3); r('execute at @e[type=wintertale:snow_friend,limit=1] run summon minecraft:zombie ~2 101 ~9 {Tags:["z"],NoAI:1b}'); r('effect give @a minecraft:night_vision 60 0 true')
    r('execute at @e[type=wintertale:snow_friend,limit=1] run tp Petya ~-3 101 ~-3 -40 10'); t=time.time()
    for k in range(6): time.sleep(.5); shoot('guard%d'%k)
    gone=wait(lambda:'No entity' in r('data get entity @e[tag=z,limit=1] Health'),40); log('PASS the guard beat a zombie' if gone else 'FAIL guard','in',round(time.time()-t))
    r('difficulty peaceful'); r('time set 6000'); r('gamemode survival @a')
    # An ordinary punch does nothing, a sneaking one takes it apart.
    r('execute at @e[type=wintertale:snow_friend,limit=1] run tp Petya ~-2 101 ~ -90 12'); time.sleep(.6); x(0,'click',1); time.sleep(.5); r('execute if entity @e[type=wintertale:snow_friend] run say PASS a punch is harmless')
    x(0,'keydown','shift'); time.sleep(.6); x(0,'click',1); time.sleep(.4); x(0,'keyup','shift'); time.sleep(1); shoot('apart'); r('execute unless entity @e[type=wintertale:snow_friend] run say PASS taken apart'); r('execute as @e[type=item] run data get entity @s Item.id'); r('data get entity Petya Inventory'); log('DONE'); raise SystemExit(0)
if os.environ.get('ONLY')=='skate':
    # A lake with a shore. Petya and Masha skate over open water, take hands, glide, spin and let go.
    for c in('setblock 0 101 0 minecraft:air','fill -20 99 -20 38 100 20 minecraft:water','fill -40 100 -20 -21 100 20 minecraft:grass_block','fill 9 101 4 9 104 4 minecraft:air','fill -17 101 -15 -7 104 -5 minecraft:air','fill -14 101 9 -11 102 9 minecraft:air','fill 12 101 -14 15 101 -11 minecraft:air','time set 6000'): r(c)
    for n in NAMES: r(f'item replace entity {n} armor.feet with wintertale:skates')
    r('tp Petya -24 101 0 -90 5'); r('tp Masha -24 101 2.2 180 5'); time.sleep(2)
    for i in(0,1): focus(i); x(i,'click',2)
    def at(n): return [float(v) for v in re.findall(r'(-?[\d.]+)d',r(f'data get entity {n} Pos'))]
    r('tp Petya -24 101 0.4 0 10'); r('tp Masha -24 101 2.2 180 10'); time.sleep(1); x(0,'click',3); time.sleep(1); shoot('skate_hands')
    for i in(0,1): x(i,'key','F5')
    r('tp Petya -24 101 0 -90 12'); r('tp Masha -24 101 1.4 -90 12'); time.sleep(1); shoot('skate_ready')
    for i in(0,1): x(i,'keydown','w')
    t=time.time(); track=[]
    for k in range(9): track.append((round(time.time()-t,2),at('Petya'),at('Masha'))); shoot('glide%d'%k); time.sleep(.25)
    # Masha stops pushing: Petya has to pull her along.
    x(1,'keyup','w')
    for k in range(5): track.append((round(time.time()-t,2),at('Petya'),at('Masha'))); shoot('pull%d'%k); time.sleep(.2)
    x(0,'keyup','w'); time.sleep(1.5)
    for q in track: print('   ',q[0],[round(v,1) for v in q[1]],[round(v,1) for v in q[2]],'apart',round(((q[1][0]-q[2][0])**2+(q[1][2]-q[2][2])**2)**.5,2),flush=True)
    p,m=at('Petya'),at('Masha'); log('PASS both are above the water' if min(p[1],m[1])>100.9 and p[0]>-18 else 'FAIL wet')
    # The spin: look at the partner and click again.
    x(0,'key','F5'); x(0,'key','F5'); r('tp Petya 0 101 0 0 12'); r('tp Masha 0 101 1.3 180 12'); time.sleep(1.5); shoot('spin_before'); x(0,'click',3); time.sleep(.4); log('duet',at('Petya'),at('Masha')); shoot('spin_eyes'); x(0,'key','F5')
    for k in range(8): time.sleep(.2); shoot('spin%d'%k)
    time.sleep(3); r('time set 18000'); r('execute as Petya at @s run tp @s 0 101 0 90 12'); r('tp Masha 0 101 -1.4 90 12'); r('effect give @a minecraft:night_vision 1 0 true'); time.sleep(2)
    for i in(0,1): x(i,'keydown','w')
    for k in range(4): time.sleep(.5); shoot('night%d'%k)
    for i in(0,1): x(i,'keyup','w')
    time.sleep(1); x(1,'keydown','shift'); time.sleep(.6); x(1,'keyup','shift'); time.sleep(.5); shoot('let_go'); r('time set 6000')
    r('tp @a -24 101 0'); spots=[(x_,z_) for x_ in range(-18,2,2) for z_ in(-2,0,2)]
    for k in range(7):
        left=sum('passed' in r(f'execute if block {a_} 100 {b_} minecraft:frosted_ice') for a_,b_ in spots); log('ICE',k*20,'s:',left,'of',len(spots))
        if left==0: break
        time.sleep(20)
    log('PASS the lake is water again' if left==0 else 'FAIL ice stays'); log('DONE'); raise SystemExit(0)
if os.environ.get('ONLY')=='sled':
    # A meadow, a river, sand and a hill; Petya steers, Masha sits behind.
    for c in('fill -6 99 -10 2 100 10 minecraft:water','fill 3 100 -10 12 100 10 minecraft:sand','fill 24 101 -10 40 101 10 minecraft:grass_block','fill -20 101 -3 -20 101 -3 minecraft:poppy','fill 14 101 -10 14 101 10 minecraft:oak_fence','time set 6000'): r(c)
    r('summon wintertale:sled -36 101.1 0.5 {Rotation:[-90f,0f]}'); r('tp @a -36 102 3 -90 10'); time.sleep(3)
    for i in(0,1): focus(i); x(i,'click',2)
    for n in NAMES: r(f'ride {n} mount @e[type=wintertale:sled,limit=1]'); time.sleep(.5)
    def where(): m=re.findall(r'(-?[\d.]+)d',r('data get entity @e[type=wintertale:sled,limit=1] Pos')); return [float(v) for v in m]
    time.sleep(1); shoot('sled_start'); x(0,'keydown','w'); track=[]; t=time.time(); jumped=False
    while time.time()-t<9:
        p=where(); track.append((round(time.time()-t,2),*p))
        if p and p[0]>7 and not jumped: jumped=True; x(0,'keydown','space')
        if p and p[0]>17: x(0,'keyup','space')
        if len(track)%4==0: shoot('sled%02d'%len(track))
        if p and p[0]>36: break
        time.sleep(.05)
    x(0,'keyup','w','keyup','space'); log('TRACK',track)
    v=[(b[1]-a[1])/(b[0]-a[0]) for a,b in zip(track,track[2:]) if len(a)>3 and len(b)>3]; log('top speed',round(max(v),1),'max height',max(p[2] for p in track if len(p)>3))
    r('execute if entity @e[type=wintertale:sled,x=20,y=100,z=-10,dx=30,dy=10,dz=20] run say PASS sled crossed the river and the fence'); r('execute if block -20 101 -3 minecraft:poppy run say PASS flower stays'); shoot('sled_end')
    time.sleep(14); shoot('sled_melted')
    # What it looks like from outside.
    r('ride Petya dismount'); r('ride Masha dismount'); r('kill @e[type=wintertale:sled]'); r('setblock 0 101 0 minecraft:air'); r('summon wintertale:sled 30 102.1 0.5 {Rotation:[-90f,0f]}')
    r('summon minecraft:armor_stand 30 103 3'); r('ride Masha mount @e[type=wintertale:sled,limit=1]'); time.sleep(1)
    r('execute as Petya at @s run tp @s 33 102.5 4.2 135 14'); time.sleep(1); shoot('sled_side_one'); x(1,'keydown','w'); time.sleep(.5); x(1,'keyup','w'); time.sleep(.6); shoot('sled_side'); r('fill -40 101 -20 40 103 20 minecraft:air replace wintertale:fight_snow'); r('fill -6 100 -10 2 100 10 minecraft:water replace minecraft:frosted_ice'); log('DONE'); raise SystemExit(0)
# --- the calendar: both open a window every game day, the painting comes once
r('fill -3 101 -21 3 105 -21 minecraft:spruce_planks'); r('setblock 0 102 -20 wintertale:advent_calendar[facing=south]')
def aim(): r('tp Petya -0.4 101 -17.4 -160.2 3'); r('tp Masha 1.4 101 -17.4 160.2 3')
r('time set 1000'); aim(); time.sleep(2)
# The first click only makes the game catch the mouse.
MIDDLE=(427,256)
def choose(i,name): time.sleep(1); shoot(name); x(i,'mousemove',*MIDDLE); time.sleep(.3); x(i,'click',1); time.sleep(4)
for i in(0,1): focus(i)
r('tp @a ~ ~ ~ 0 -60'); time.sleep(.7); [x(i,'click',3) for i in(0,1)]; time.sleep(.5); aim(); time.sleep(1)
# A sneaking click must be an ordinary one: nothing may hint at the photo.
x(0,'keydown','shift'); time.sleep(.6); x(0,'click',3); time.sleep(.6); shoot('calendar_sneak'); x(0,'keyup','shift')
for i in(0,1): focus(i); x(i,'click',3)
time.sleep(1); 
for i in(0,1): x(i,'click',3)
time.sleep(1); shoot('calendar_same_day')
for day in range(1,13):
    r('time add 24000'); time.sleep(.6)
    for i in((0,1) if day%2 else (1,0)): x(i,'click',3); time.sleep(.7)
    if day==4: shoot('calendar_mid')
time.sleep(1.5); shoot('calendar_end')
logs=[open(n+'.log',errors='replace').read() for n in NAMES]
log('PASS only Petya knows' if 'всё готово' in logs[0] and 'всё готово' not in logs[1] else 'FAIL secret',re.findall(r'CHAT\] (Зимняя сказка.*|\?+ \?+: .*)',logs[0]))
for n,l in zip(NAMES,logs): w=re.findall(r'(?:Окошко|\?{6}) (\d+) .. 12',l); log('windows',n,w)
r('execute as @e[type=item] run tp @s Petya'); time.sleep(2); r('execute if items entity @a container.* wintertale:photo_painting[wintertale:photo] run say PASS calendar painting has the photo'); c=r('clear @a wintertale:photo_painting 0'); log('PASS one painting' if re.search(r'\b1 ',c) else 'FAIL painting count'); r('clear @a')
r('setblock 0 103 -20 minecraft:air'); r('setblock 0 102 -20 wintertale:photo_painting[facing=south]'); r('tp Petya 0.5 101 -15.5 180 -3'); r('tp Masha 3 101 -13 180 0'); time.sleep(2); shoot('painting')
x(0,'click',3); choose(0,'photo_menu'); shoot('photo_painting'); r('execute if block 0 102 -20 wintertale:photo_painting[filled=true] run say PASS photo reached the server'); r('data get block 0 102 -20')
r('tp Masha 2.6 101 -17.5 150 0'); time.sleep(1.5); shoot('photo_near')
r('setblock 0 102 -20 minecraft:air destroy'); time.sleep(1); r('execute as @e[type=item] run tp @s Petya'); time.sleep(1.5); r('execute if items entity Petya container.* wintertale:photo_painting[wintertale:photo] run say PASS dropped painting keeps the photo'); r('clear @a')
r('give Petya wintertale:photo_painting'); time.sleep(1); shoot('painting_item'); r('clear @a'); r('time set 6000')
if os.environ.get('ONLY')=='calendar': log('DONE'); raise SystemExit(0)
# --- players against each other
gather()
# The first click only makes the game catch the mouse.
r('tp @a ~ ~ ~ 0 -60'); time.sleep(1)
for i in(0,1): x(i,'click',3)
gather(); shoot('start'); x(0,'keydown','shift'); time.sleep(.7); x(0,'click',3); time.sleep(.5); x(0,'keyup','shift'); time.sleep(1); shoot('pvp_start')
r('tp Petya 0.5 101 6.5'); r('tp Masha 0.5 101 -4.5'); r('tag @a add pvp'); time.sleep(3); hold(True); t=time.time()
while time.time()-t<30: time.sleep(5); shoot()
hold(False); shoot('pvp'); r('tag @a remove pvp')
wait(lambda:'Snow fight over' in text(),110); log('PVP',re.findall(r'Snow fight over.*',text())); shoot('pvp_end')
# --- both against the snowmen
r('clear @a'); gather(); x(0,'click',3); time.sleep(2); shoot('pve_start'); first=True; wave=1; end=time.time()+840; k=0
if 'Snowman fight started with 2 players' not in text(): log('FAIL the heap did not start the fight')
time.sleep(3); r('execute as Petya at @s run tp @s 0.5 104 12 180 25'); time.sleep(1); shoot('snow_spread'); r('tag @a add pve'); hold(True); seen=set(); lost=0
while time.time()<end:
    time.sleep(1.2); k+=1; strafe(k//2); now=text()
    if k%5==0: shoot(); r('time set 6000')
    for m in re.findall(r'Snowman fight: .*',now):
        if m not in seen: seen.add(m); log(m); time.sleep(.6); shoot('ev%02d'%len(seen))
    n=len(re.findall('Snowman fight lost',now))
    if n>lost:
        lost=n; wave=int(re.findall(r'lost on wave (\d)',now)[-1]); log('lost on wave',wave); shoot(f'lost{n}'); time.sleep(1.5); r('tp @a 2 101 2'); r(f'execute positioned 0 101 0 run snowmen {wave}'); hold(False); time.sleep(.3); hold(True)
    if 'Snowman fight won' in now: log('PASS won'); break
hold(False); [x(i,'keyup','a','keyup','d') for i in(0,1)]; shoot('won'); r('tag @a remove pve'); r('data get entity Petya Inventory'); r('execute if entity @e[type=#duo:snowmen] run say FAIL snowmen left'); r('attribute Masha minecraft:movement_speed get'); r('attribute Masha minecraft:jump_strength get')
r('execute if items entity Masha container.* wintertale:ice_crown run say PASS crown')
r('execute if block 14 101 0 minecraft:snow[layers=3] if block 13 101 -13 minecraft:wheat if block 13 100 -13 minecraft:farmland run say PASS crops and real snow untouched')
r('execute if block -14 102 -12 minecraft:air run say PASS no snow in the house'); time.sleep(3); shoot('melting'); time.sleep(11); log('left after the fight:'); r('fill -21 97 -21 21 112 21 minecraft:air replace wintertale:fight_snow'); shoot('melted')
# --- the crown on the head and on the floor, and all four snowmen in a row
r('item replace entity Masha armor.head with wintertale:ice_crown'); r('setblock 2 101 0 wintertale:ice_crown'); r('tp Petya 0.5 101 4.5 180 12'); r('tp Masha 0.5 101 1.4 0 0'); time.sleep(3); shoot('crown')
r('tp Petya 2.5 101 2.5 180 40'); time.sleep(1); shoot('crown_block')
r('fill 0 101 0 2 101 0 minecraft:air')
for i,n in enumerate(('plain','quick','big','king')): r(f'summon wintertale:snowman_{n} {(-3.4,-1.2,1.4,5)[i]} 101 0.5 {{NoAI:1b,Rotation:[0f,0f]}}')
r('tp Petya 1 101.5 9 180 2'); r('time set 6000'); r('tp Masha 1 101 14 0 0'); time.sleep(3); shoot('row')
r('kill @e[type=#duo:snowmen]'); r('execute if entity @e[type=#duo:snowmen] run say FAIL kill'); r('tp Masha 1 101 2 0 0'); r('summon wintertale:snowdrift 1.5 101 2.5'); r('summon wintertale:snowman_king -4 101 0.5 {Rotation:[-40f,0f]}'); r('tp Petya 1 101.5 7 180 10'); time.sleep(2); shoot('drift'); log('DONE')
