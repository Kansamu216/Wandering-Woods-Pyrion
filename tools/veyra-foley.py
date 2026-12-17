"""Render Pyrion mono positional effects. Run from the project root with numpy, scipy and soundfile.
Place Kenney's CC0 packs in build/veyra-foley as impact-sounds.zip and rpg-audio.zip.
Run python tools/veyra-foley.py. The renderer uses the current event paths and clip lengths,
writes replacement clips to build/veyra-foley/staged, and records the sample list in samples.json.
Sources
https://kenney.nl/assets/impact-sounds
https://kenney.nl/assets/rpg-audio
"""
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO
from functools import lru_cache
import json
import zlib
import numpy as np
from scipy import signal
import soundfile as sf

ROOT = Path('build/veyra-foley')
ASSETS = Path('src/main/resources/assets/pyrion')
RATE = 44100
TAU = 2*np.pi
sources = {}
for pack in ['impact-sounds', 'rpg-audio']:
    archive = ZipFile(ROOT / (pack + '.zip'))
    if b'CC0' not in archive.read('License.txt'):
        raise ValueError(f'Expected Kenney CC0 license in {pack}')
    for path in archive.namelist():
        if path.startswith('Audio/') and path.endswith('.ogg'):
            sources[Path(path).stem] = archive, path


def timeline(seconds):
    return np.arange(max(2, round(seconds * RATE))) / RATE


def rms(x):
    return np.sqrt(np.mean(x*x) + 1e-16)


def window_level(x):
    # Sliding 60 ms, evaluated every 5 ms to include very short impacts.
    n = min(len(x), 2646)
    energy = np.r_[0, np.cumsum(x*x)]
    return np.sqrt((energy[n::220]-energy[:-n:220]).max()/n + 1e-16)


@lru_cache(None)
def bands(lo, hi):
    return signal.butter(2, (lo, hi), btype='bandpass', fs=RATE, output='sos')


def band(x, lo, hi):
    return signal.sosfilt(bands(lo, hi), x)


@lru_cache(None)
def sample(key):
    archive, file = sources[key]
    x, rate = sf.read(BytesIO(archive.read(file)), always_2d=True)
    x = x.mean(axis=1)
    threshold = np.max(abs(x))*.018
    active = np.flatnonzero(abs(x)>threshold)
    x = x[max(0,active[0]-100):active[-1]+int(.075*rate)]
    if rate != RATE:
        x = signal.resample_poly(x, RATE, rate)
    return x / window_level(x)


def pitch_shift(x, pitch):
    return signal.resample_poly(x,100,round(100*pitch))


class Scene:
    def __init__(self, key, variant, seconds):
        self.rng = np.random.default_rng(zlib.crc32(key.encode()))
        self.v = variant
        self.mix = np.zeros(round(seconds*RATE))
        self.used = []

    def drift(self, t, hz):
        count = max(3, round(t[-1]*hz)+1)
        return np.interp(t, np.linspace(0,t[-1],count), self.rng.uniform(-1,1,count))

    def add(self, at, x, amp):
        start = round(at*RATE)
        n = min(len(x),len(self.mix)-start)
        if n < 8:
            return
        y = x[:n] * amp
        edge = min(n//3, 550)
        y[-edge:] *= np.linspace(1,0,edge)**2
        y[:min(n,15)] *= np.linspace(0,1,min(n,15))
        self.mix[start:start+n] += y

    def hit(self, at, name, gain=1., pitch=1., offset=0, dark=12400):
        key = name
        if name not in sources:
            prefix = '' if name.startswith('footstep_') else 'impact'
            key = f'{prefix}{name}_{(self.v+offset)%5:03d}'
        self.used.append(key)
        x = pitch_shift(sample(key), pitch*self.rng.uniform(.968,1.034))
        self.add(at, band(x,38,dark),gain)

    def noise(self, at, length, low, high, amp, attack=.15, decay=1.5, wobble=0):
        t = timeline(length)
        u = t/length
        x = band(self.rng.normal(size=len(t)), low, high)
        env = np.sin(.5*np.pi*np.minimum(u/attack,1))**1.5
        env *= np.minimum((1-u)/(1-attack),1)**decay
        env *= 1+.18*self.drift(t,8)+.12*self.drift(t,39)
        if wobble:
            env *= .79+.21*np.sin(TAU*(t*wobble+.19*self.drift(t,8)))
        self.add(at, x*env, amp/rms(x))

    def tone(self, at, length, freq, amp, end=None, attack=.002, damp=5):
        t = timeline(length)
        glide = 0 if end is None else end-freq
        phase = TAU*t*(freq+.5*glide*t/length)
        env = np.minimum(t/attack,1)*np.exp(-damp*t/length)
        self.add(at,np.sin(phase)*env,amp)

    def crystal(self, at, length, freq, amp):
        for n,(ratio,weight) in enumerate([(1,1),(2.008,.31),(2.694,.085),(4.11,.065)]):
            self.tone(at+n*.001,length/(1+.27*n),freq*ratio,amp*weight,attack=.009,damp=4)
        self.tone(at+.003,length*.78,freq+3.4,amp*.32,attack=.022)

    def thump(self, at, amp, depth=72):
        t = timeline(.51)
        wave = np.sin(TAU*(depth*.76*t + depth*.052*(1-np.exp(-t/.034))))
        self.add(at,wave*np.minimum(t/.004,1)*np.exp(-13*t),amp*1.55)
        self.noise(at,.3,48,250,amp*.65,.035,2.4)
        self.noise(at,.09,310,1800,amp*.25,.043,2.9)

    def air(self, at, length, amp, peak=.32):
        self.noise(at,length,85,490,amp,peak,2.3)
        self.noise(at,length*.83,410,1650,amp*.68,peak,2.5)
        self.noise(at,length*.76,1800,6300,amp*.23,peak,2.8)

    def scatter(self, at, length, material, count, amp, pitch=1):
        for i in range(count):
            u = self.rng.uniform()**1.5
            self.hit(at+u*length,material,amp*(1-.65*u)*self.rng.uniform(.5,1),
                     pitch*self.rng.uniform(.72,1.36),i)

    def rustle(self, at, length, amp):
        self.noise(at,length,670,4500,amp*.5,.36,1.1)
        for _ in range(int(26*length)+3):
            u = self.rng.uniform(.02,.89)
            self.noise(at+length*u,self.rng.uniform(.02,.135),1300,7400,
                       amp*np.sin(np.pi*u)*self.rng.uniform(.2,.68),.21,1.8)

    def liquid(self, at, length, amp, fall=False, base=645):
        self.noise(at,length,180,940,amp*.7,.24,1.4,6)
        self.noise(at,length,850,5100,amp*.43,.18,1.18)
        for _ in range(round(78*length)):
            u = self.rng.random()*.91
            f = base*2**self.rng.uniform(-1,1.3)*(.74+.58*(1-u if fall else u))
            t = timeline(self.rng.uniform(.03,.092))
            shape = np.exp(-6*t/t[-1])*np.minimum(1,t/.0012)
            bubble = np.sin(TAU*t*f*(1+.2*t/t[-1]))*shape
            self.add(at+length*u,bubble,amp*self.rng.uniform(.22,.93)*(1-u*.68))

    def voice(self, at, length, pitch, amp, lift=.52, tract=1, falling=False):
        # Irregular pulsing source with separate resonances for the throat and nasal cavity.
        t = timeline(length)
        u = t/length
        bend = np.interp(u,[0,.04,.13,.39,.65,.9,1],[-.2,.15,1,.74,.61,-.17,-.35])
        if falling:
            bend = .6-1.25*u
        hz = pitch*(1+lift*bend+.028*self.drift(t,29)+.015*np.sin(TAU*5.7*t))
        phase = np.cumsum(hz/RATE)
        throat = np.tanh(2.2*signal.sawtooth(TAU*phase,.18))
        throat *= .86+.22*np.sin(np.pi*phase)+.21*self.drift(t,48)
        throat += .19*self.rng.standard_normal(len(t))
        vocal = np.zeros_like(t)
        for frequency, width, level in [(480,145,1),(984,212,.69),(1810,310,.28),(3060,420,.09)]:
            b,a = signal.iirpeak(frequency*tract,frequency/width,fs=RATE)
            resonant = signal.lfilter(b,a,throat)
            vocal += level*resonant/rms(resonant)
        vocal += .32*np.sin(TAU*phase)
        env = np.interp(u,[0,.025,.086,.18,.31,.62,.89,1],[0,.35,1,.92,.51,.32,.09,0])
        self.add(at,vocal*env,amp)
        self.noise(at,length,180,1600,amp*.43,.12,2.1,17)

    def space(self, tail, gain):
        # Sparse early reflections blend into a diffuse, darker tail.
        impulse = self.rng.standard_normal(round(tail*RATE))
        t = np.arange(len(impulse))/RATE
        impulse *= np.exp(-5*t/tail)*np.clip((t-.019)*70,0,1)
        impulse /= np.linalg.norm(impulse)
        for delay,level in [(.023,.52),(.043,-.36),(.071,.23)]:
            impulse[round((delay+self.rng.uniform(-.003,.005))*RATE)] += level
        wet = signal.fftconvolve(band(self.mix,135,4750),impulse)[:len(self.mix)]
        self.mix += gain*wet

    def master(self, level, peak):
        x = band(self.mix,36,14600)
        x *= 10**(level/20)/window_level(x)
        limit = 10**(peak/20)
        # A soft knee only on the tips of transients. Leave the body linear.
        excess = np.maximum(abs(x)-.72*limit,0)
        x -= np.sign(x)*(excess-.28*limit*np.tanh(excess/(.28*limit)))
        x[:36] *= np.linspace(0,1,36)
        x[-1700:] *= np.linspace(1,0,1700)**2
        assert np.isfinite(x).all() and abs(x).max()>.015
        return x


def forge(s, name):
    hit = s.hit
    if name == 'awaken':
        hit(0,'Metal_heavy',.63,.59)
        s.thump(.025,.59)
        s.noise(.03,1.74,65,370,.29,.57,1.6,15)
        s.tone(.05,1.61,52,.39,129,.45,1.2)
        for i in range(9):
            hit(.3+.155*i-.0038*i*i,'Metal_light',.12+i*.019,.53+.04*i,i)
        s.crystal(.26,1.25,392,.22)
        s.crystal(.59,1.17,588,.16)
        hit(1.44,'metalLatch',.57,.62)
        hit(1.51,'Plate_heavy',.81,.65)
        s.thump(1.51,.91)
    elif name == 'lock':
        hit(0,'metalLatch',.71,.88)
        hit(.067,'Metal_medium',1.1,.76)
        hit(.082,'metalClick',.33,1.09)
        s.thump(.065,.53,116)
        s.tone(.074,.29,647,.26,624)
    elif name == 'step':
        hit(0,'footstep_concrete',.77,.58)
        hit(.012,'Plate_heavy',.65,.64)
        s.thump(.009,1.23,86)
        hit(.081,'Metal_light',.29,.67)
        s.scatter(.067,.116,'Mining',3,.18)
    elif name == 'guard':
        hit(0,'Metal_heavy',1.1,1.04)
        hit(.016,'Plate_medium',.52,.91)
        s.thump(.002,.72,126)
        s.crystal(.011,.37,738,.52)
    elif name == 'swing':
        s.air(0,.325,.94,.255)
        hit(.004,'cloth'+str(1+s.v),.56,1.51)
        hit(.026,'Metal_light',.2,.69)
        s.tone(.015,.227,357,.43,158,.048,2.7)
    elif name == 'slam':
        hit(0,'Mining',.84,.7)
        hit(.005,'Metal_heavy',.98,.68)
        s.thump(.006,1.6,72)
        s.noise(.022,.77,49,480,.52,.06,2.4)
        s.scatter(.041,.38,'Mining',11,.38,.87)
        s.scatter(.055,.41,'Plate_light',5,.15)
    elif name in ('jet','launch','burst','vent'):
        hit(0,'metalLatch',.62,.64)
        if name == 'vent':
            s.noise(.032,1.06,810,6100,.75,.056,1.8)
            s.noise(.02,.88,200,1130,.61,.16,1.7,31)
            hit(.23,'Plate_medium',.31,.68)
        else:
            length = {'jet':.71,'launch':.46,'burst':.91}[name]
            s.thump(.021,1.38 if name=='burst' else 1.04,81)
            s.noise(.011,length,57,510,.84,.13,1.66,24)
            s.noise(.018,length*.84,450,3200,.41,.09,2.06,39)
            if name == 'burst':
                s.scatter(.04,.52,'Mining',13,.33,.78)
            elif name == 'jet':
                s.tone(.035,.58,98,.52,208,.14,1.9)
            else:
                s.tone(.017,.26,470,.41,130,.024,2.9)
                hit(.017,'Metal_medium',.4,.75)
    elif name == 'down':
        s.tone(0,.74,158,.64,44,.053,1.9)
        s.noise(0,.89,260,2600,.43,.16)
        for i in range(5):
            hit(.038+.029*i+.018*i*i,'Metal_medium',.32,.91-.1*i,i)
        s.thump(.57,1.22,64)
        hit(.57,'Plate_heavy',1,.52)
        s.scatter(.58,.48,'Metal_light',8,.36)
    else:
        raise KeyError(name)
    return {'step':-18.8,'lock':-15.8,'swing':-16,'guard':-16,'jet':-17,
            'burst':-15.8,'vent':-18.2,'slam':-13.4}.get(name,-15)


def crown(s,name):
    hit = s.hit
    if name == 'breath':
        s.noise(0,.49,165,995,.91,.15,2.9,18)
        s.noise(.021,.44,950,4150,.41,.16,2.4)
        s.voice(.02,.39,105,.32,.14,.68)
    elif name == 'bellow':
        s.voice(.004,1.15,128+s.v*11,.9,.62,.95)
        s.noise(0,.41,385,2260,.26,.16,1.9,32)
        s.voice(.54,.69,91,.11,.18,.69,True)
    elif name == 'bloom':
        s.rustle(.02,1.43,.52)
        hit(.02,'creak2',.27,.77)
        for i,f in enumerate([294,440,588,880,1176]):
            s.crystal(.09+.134*i,1.55,f,.48-.05*i)
    elif name in ('roots','stamp','break'):
        hit(0,'Wood_heavy',1,.74)
        hit(.009,'footstep_grass',.71,.72)
        s.thump(.006,1.41 if name=='stamp' else .78,83)
        s.scatter(.024,.29,'Plank_medium',7,.36,.92)
        s.rustle(.042,.59,.52)
        if name=='roots':
            hit(.01,'creak3',.49,.55)
            s.scatter(.025,.36,'Wood_light',9,.49)
        if name=='break':
            hit(.02,'chop',.73,1.1)
            s.scatter(.015,.37,'Glass_medium',9,.35)
            s.crystal(.027,.84,752,.43)
    elif name == 'rush':
        for i,at in enumerate([0,.082,.235,.321,.47]):
            hit(at,'Wood_medium',.74,.68,i)
            hit(at+.015,'footstep_grass',.59,1,i)
            s.thump(at,.64,118)
        s.air(.012,.63,.47)
    elif name == 'sweep':
        s.air(0,.35,.96,.19)
        s.rustle(.012,.32,.69)
        hit(.043,'Plank_medium',.39,1.28)
    elif name == 'sap':
        s.crystal(.003,.45,618,.69)
        s.crystal(.062,.45,932,.33)
        s.noise(0,.36,410,2910,.32,.29,1.95)
        hit(.002,'Glass_light',.24,.76)
    elif name == 'fade':
        s.voice(.01,1.1,133,.79,.51,.93,True)
        s.rustle(.23,1.21,.61)
        s.crystal(.31,1.39,588,.47)
        s.crystal(.69,1.19,392,.49)
    else:
        raise KeyError(name)
    return {'breath':-18.3,'bellow':-15.8,'bloom':-20.2,'sap':-20.7,'stamp':-13.8,
            'roots':-16.1,'rush':-15.6,'fade':-17.6}.get(name,-16)


def workshop(s,name):
    hit = s.hit
    if name == 'kiln':
        s.noise(0,1.69,75,396,1,.19,1.15,13)
        s.noise(.053,1.51,390,1660,.43,.31,1.1,9)
        for _ in range(29):
            at = s.rng.uniform(.09,1.49)
            s.noise(at,s.rng.uniform(.015,.077),815,7580,s.rng.uniform(.19,1.14),.022,3)
    elif name == 'furnace':
        hit(0,'creak'+str(1+s.v),.29,.71, dark=2200)
        s.noise(.012,1.3,78,490,.97,.39,1.49,7)
        s.noise(.146,1.02,480,2870,.56,.31,1.68)
        hit(1.01,'Wood_medium',.42,.62)
        hit(1.045,'Plate_medium',.19,.8)
    elif name in ('hoist','gear','crank','wrench'):
        count,step,freq,material = {'hoist':(7,.071,.8,'Metal_light'),
            'gear':(5,.154,.58,'Wood_light'),'crank':(6,.061,.85,'Wood_medium'),
            'wrench':(4,.037,1.23,'Metal_light')}[name]
        for i in range(count):
            start = .006+i*step+s.rng.uniform(0,.006)
            strength = (.95 if i%3==0 else .62)*(1-.28*i/count)
            hit(start,material,strength,freq*(.97+i*.022),i,5100)
            if name=='gear':
                hit(start+.021,'Metal_light',.27,.66,i,3950)
        s.noise(0,step*count+.12,127,1160,.43,.41,1.16)
        if name=='hoist':
            hit(.011,'creak3',.52,.66)
            hit(.485,'metalLatch',.86,.72)
        if name=='wrench':
            hit(.144,'metalLatch',1.54,1.08)
        if name=='crank':
            hit(.282,'Wood_heavy',1.14,.87)
    elif name in ('strike','inlay'):
        hit(0,'Metal_heavy',1.01,.78 if name=='strike' else 1.11)
        hit(.004,'Plate_heavy',.73,.89)
        s.thump(0,1.06,114)
        if name=='strike':
            for f,g in [(413,.47),(786,.42),(1239,.29),(2047,.12),(3430,.075)]:
                s.tone(.005,.82,f*(1+s.v*.008),g,damp=4.4)
            s.scatter(.039,.123,'Metal_light',4,.21,1.42)
        else:
            hit(.022,'Glass_light',.68,1.13)
            s.crystal(.023,.79,990,.61)
            s.crystal(.08,.63,1485,.29)
    elif name in ('pour','temper','pipe','wheel'):
        if name=='wheel':
            s.liquid(0,1.28,.73,True,481)
            s.noise(.061,1.19,79,477,.61,.31)
            hit(.159,'Wood_heavy',.49,.69)
            hit(.388,'creak3',.28,.76)
        elif name=='temper':
            hit(0,'Metal_medium',.87,.81)
            s.noise(.022,.919,740,7200,.72,.08,2.3)
            s.liquid(.043,.61,.48)
        else:
            s.liquid(0,.79 if name=='pour' else .61,.68,True,431)
            if name=='pour':
                s.crystal(.22,.59,587,.28)
            else:
                s.noise(.02,.64,86,392,.88,.31,1.4)
    elif name in ('sail','precision'):
        s.air(0,1.24,.68,.43)
        hit(.048,'cloth'+str(1+s.v),.84,.61)
        if name=='sail':
            hit(.343,'Wood_medium',.32,.63)
            hit(.33,'cloth4',.49,.74)
        else:
            s.air(.424,.79,.49,.36)
            for i in range(4):
                hit(.31+i*.108,'Metal_light',.23,.71,i,3800)
    elif name=='drop':
        f=614+s.v*57
        s.tone(.002,.143,f,1,f*1.32,.003)
        s.tone(.079,.085,f*1.48,.41,f*1.71)
        s.crystal(.029,.49,880,.16)
        s.noise(.002,.068,657,4056,.19,.12)
    elif name in ('fit','release'):
        hit(0,'Wood_heavy' if name=='fit' else 'metalLatch',1,.9)
        hit(.018,'cloth3',.72,.78)
        hit(.253,'metalLatch' if name=='fit' else 'Wood_medium',1.17,.79)
    elif name=='gauge':
        hit(0,'metalLatch',.75,1.34)
        s.tone(.032,.19,842,.43,876)
    else:
        raise KeyError(name)
    return {'kiln':-22.3,'furnace':-21.6,'gear':-23.1,'sail':-22.2,'precision':-23,
            'wheel':-22,'hoist':-20,'strike':-13.1,'inlay':-14.2,'drop':-21,
            'pipe':-23.5,'gauge':-21.3,'temper':-17.2,'pour':-17.8}.get(name,-17.1)



def insects(s, at, length, pitch, strength, tempo):
    t = timeline(length)
    u = t/length
    phase = np.cumsum((pitch + 61*s.drift(t, 21) + 95*np.sin(np.pi*u))/RATE)
    song = np.sin(TAU * phase) + .3*np.sin(TAU * 1.48 * phase)
    song += .46*band(s.rng.standard_normal(len(t)), 2000, 4800)
    pulses = np.maximum(0, .36 + .64*np.sin(TAU*(t*tempo + .1*s.drift(t, 18))))
    env = np.sin(np.pi*u)**1.35 * pulses * (1+.19*s.drift(t, 21))
    s.add(at, song*env, strength)


def ambient(s, name):
    if name == 'call':
        for i in range(3):
            insects(s, i*.42, .43-i*.025, 2770+84*s.v, .85-i*.15, 61+s.v*5)
        s.rustle(.02, 1.21, .068)
        return -25.9
    cave = name in ('glowroot_grotto', 'underriver', 'hanging_forest')
    s.noise(.03, 4.23, 64 if cave else 115, 470 if cave else 1190, .44, .42, 1.48)
    if name in ('highwood', 'plum_glade', 'banyan_grove', 'fig_bank', 'firefly_wood'):
        s.rustle(.01, 3.76, .44)
        s.rustle(1.9, 2.12, .26)
    if name in ('highwood', 'plum_glade'):
        s.noise(.48, 3.67, 170, 1310, .41, .58, 1.16)
        s.rustle(.38 + s.v*.83, 1.03, .26)
        return -29.7
    elif name == 'banyan_grove':
        s.hit(.44, 'creak'+str(1+s.v), .13, .41, dark=810)
        s.rustle(2.23, 1.44, .38)
        return -30.1
    elif name in ('fig_bank', 'glowroot_grotto'):
        for _ in range(4 if cave else 11):
            at = s.rng.uniform(.33, 3.2)
            freq = s.rng.uniform(411, 968) * (.83 if cave else 1.28)
            s.tone(at, .14, freq, 1.47, freq*1.41)
            s.tone(at+.023, .12, freq*1.73, .46, freq*2)
            s.noise(at, .079, 1300, 5200, .29, .12)
        if cave:
            s.crystal(.91, 2.81, 448, .26)
    elif name in ('flooded_valley', 'underriver'):
        s.liquid(.32, 3.54, .49, True, 587 if not cave else 354)
        s.noise(.24, 3.9, 370, 2600, .52, .57, 1.13)
        if not cave:
            s.rustle(1.42+s.v*.51, .73, .21)
            return -29.4
    elif name == 'firefly_wood':
        for i in range(4):
            for j in range(3):
                insects(s, .39+i*.83+j*.15, .14, 2960+s.v*162, .73, 43)
        insects(s, 2.3, .74, 2010, .22, 68)
    elif name == 'hanging_forest':
        s.noise(.14, 3.9, 170, 810, .48, .56, 1.07)
        s.tone(.34, 3.52, 232+s.v*19, .42, 247, 1.18, 1.62)
        s.rustle(1.13, 2.7, .32)
    else:
        raise KeyError(name)
    return -25.4 if cave else -25.9


def material(s, name):
    kind, action = name.split('_')
    step, contact, chips, pitch = {
        'ore': ('footstep_concrete', 'Mining', 'Plate_light', .71),
        'clay': ('footstep_carpet', 'Plate_medium', 'Plank_medium', .87),
        'wood': ('footstep_wood', 'Wood_heavy', 'Plank_medium', .89),
        'bronze': ('footstep_concrete', 'Metal_medium', 'Metal_light', .74),
        'leaf': ('footstep_grass', 'footstep_grass', 'footstep_grass', 1.16)
    }[kind]
    if action == 'step':
        s.hit(0, step, .75, (.92, 1.04, .96)[s.v % 3])
        s.hit((.035, .012, .022)[s.v % 3], contact, .52, pitch*1.28, 2, 5400)
        s.hit((.011, .036, .049)[s.v % 3], f'footstep0{s.v+3}', .47, .94, dark=4500)
    elif action == 'break':
        s.hit(0, contact, .89, pitch)
        s.scatter(.016, .275, chips, 8, .59, pitch*1.28)
        s.noise(0, .36, 330, 3500, .36, .135, 2.5)
    elif action == 'hit':
        s.hit(0, contact, .77, pitch*1.35, 2, 6600)
        s.hit(.007, chips, .3, pitch*1.19, 3, 5900)
    elif action == 'place':
        s.hit(0, contact, .91, pitch*(.94+.091*s.v))
        s.hit(.016+s.v*.022, step, .55, .8, 1)
        if kind == 'wood':
            s.hit(.011, chips, .49, .91, 2)
        if kind != 'leaf':
            s.thump(.004, .43, 123)
    else:
        raise KeyError(action)
    if kind == 'leaf':
        s.rustle(0, .37 if action in ('break', 'place') else .19, .79)
    elif kind == 'bronze':
        s.tone(.005, .33, 463+s.v*17, .24)
    elif kind == 'clay':
        s.hit(.003, 'Soft_medium', .67, .72)
    return {'step':-20.4, 'hit':-19.3, 'place':-16.4, 'break':-16.8}[action]


def interactions(s, name):
    if name == 'read':
        s.hit(0, 'bookOpen', 1, .71)
        s.hit(.071, 'bookFlip2', .63, .94)
        s.hit(.24, 'bookPlace3', .45, .87)
    elif name == 'page':
        s.hit(.002, 'bookFlip'+str(1+s.v), 1, [1.56, 1.39, .95][s.v])
        s.noise(0, .22, 610, 5240, .37, .47)
    elif name in ('fill', 'empty', 'refill', 'flask'):
        s.liquid(0, .72 if name=='empty' else .49, .69, name=='empty', 518)
        if name == 'flask':
            s.hit(.012, 'Plate_light', .41, .83)
            s.tone(.034, .33, 287, .56, 393)
        elif name == 'refill':
            s.hit(.38, 'metalLatch', .61, .91)
            s.crystal(.14, .55, 587, .44)
        else:
            s.hit(.021, 'metalPot3', .21, 1.15)
    elif name == 'equip':
        s.hit(0, 'clothBelt2', .63, 1.04)
        s.hit(.073, 'Metal_medium', .63, .89)
        s.hit(.178, 'metalLatch', 1, 1)
    elif name in ('air', 'boost', 'dash', 'wave'):
        length = {'air':.72, 'boost':.61, 'dash':.35, 'wave':.6}[name]
        s.air(0, length, .97, .23 if name!='wave' else .15)
        if name == 'air':
            s.liquid(.079, .55, .31, False, 384)
        elif name == 'wave':
            s.tone(.018, .45, 710, .67, 218, .05, 3)
            s.crystal(.064, .66, 990, .39)
        else:
            s.hit(.007, 'metalLatch', .52, .97)
            s.noise(.021, length*.88, 89, 600, .67, .11, 1.73, 24)
    elif name == 'land':
        s.hit(0, 'footstep_concrete', .86, .68)
        s.thump(0, 1, 130)
        s.hit(.053, 'Plate_medium', .33, .76)
        s.noise(.018, .42, 510, 3810, .43, .15)
    elif name == 'dig':
        s.hit(0, 'Metal_light', .59, .81, dark=4500)
        s.noise(.004, .205, 292, 1510, .66, .11, 2.3, 40)
    elif name in ('depleted', 'lens', 'lens_miss'):
        s.hit(0, 'Wood_light', .51, 1.2)
        if name == 'depleted':
            s.tone(.007, .165, 469, .96)
            s.tone(.158, .197, 314, .86)
        elif name == 'lens':
            s.crystal(.002, .59, 587, .93)
            s.crystal(.098, .49, 880, .74)
        else:
            s.tone(.003, .27, 406, .7, 290)
    else:
        raise KeyError(name)
    return {'read':-20.5,'page':-23.5,'dig':-23,'dash':-21,'air':-21,'depleted':-20,
            'lens':-19,'lens_miss':-22,'boost':-20.6,'land':-16.3}.get(name, -18.6)


def grove(s, name):
    if name in ('return', 'enter'):
        s.air(.009, 1.45, .61, .25 if name=='return' else .49)
        s.rustle(.064, 1.17, .45)
        frequencies = [220, 330, 440, 660] if name=='enter' else [660, 440, 330, 220]
        for i, f in enumerate(frequencies):
            s.crystal(.065+i*.155, 1.14, f, .53)
    elif name in ('cache', 'seal', 'totem', 'echo', 'tap', 'lamp'):
        contact = {'cache':'metalLatch', 'seal':'Plank_medium', 'totem':'Wood_heavy',
                   'echo':'Mining', 'tap':'Mining', 'lamp':'metalClick'}[name]
        s.hit(0, contact, .79, .91)
        if name=='cache':
            s.hit(.077, 'creak3', .54, .84)
            s.hit(.185, 'Wood_medium', .66, .78)
        elif name=='lamp':
            s.noise(.05, .62, 670, 3870, .41, .19)
        notes = {'cache':[440,660,880], 'seal':[660], 'totem':[523,784],
                 'echo':[479,718], 'tap':[479], 'lamp':[988]}[name]
        for i, f in enumerate(notes):
            start = .025 + (.32 if name=='echo' else .102)*i
            if name == 'cache':
                start += .2
            s.crystal(start, min(1.3, len(s.mix)/RATE-start), f, .72)
    elif name in ('cut', 'fruit', 'resin', 'pluck'):
        s.rustle(0, .34, .61)
        sound = {'cut':'metalLatch','fruit':'Wood_light','resin':'Wood_medium','pluck':'footstep_grass'}[name]
        s.hit(.033, sound, .68, 1.23)
        if name == 'resin':
            s.liquid(.063, .41, .53, True, 390)
        elif name == 'fruit':
            s.tone(.071, .111, 392, .78, 708)
    else:
        raise KeyError(name)
    return -18.2 if name in ('cache','return','enter','echo') else -20.9


def animals(s, name):
    if name in ('doe','boar','badger','turtle','forage'):
        pitch, length, tract = {'doe':(288,.76,1.37), 'boar':(95,.32,.74), 'badger':(167,.31,.94),
                                'turtle':(81,.6,.64), 'forage':(157,.27,.9)}[name]
        s.voice(.01, length, pitch, .74, .17+s.v*.075, tract, name=='turtle')
        if name in ('boar','badger'):
            s.voice(.34+s.v*.12, .31, pitch*.97, .57, .11, tract)
        elif name=='forage':
            s.rustle(.044, .49, .62)
            s.scatter(.082, .43, 'footstep_grass', 5, .37)
        elif name=='turtle':
            s.noise(.053, .72, 140, 1210, .73, .22, 1.67)
    elif name in ('hare','glider'):
        # Short, close breaths so several animals in a canopy do not form a chorus.
        if name == 'hare':
            s.noise(.01, .119, 390, 1840, .51, .12)
            s.noise(.18+s.v*.03, .127, 410, 1370, .34, .16)
        else:
            s.rustle(.016, .33, .46)
            s.noise(.03, .21, 380, 820, .34, .16)
            s.tone(.041, .098, 473+23*s.v, .095, 429+22*s.v)
        return -29.6
    elif name == 'glide':
        s.hit(.009, 'cloth'+str(s.v+1), .84, .82)
        s.air(0, .56, .59)
    elif name in ('shell','crab'):
        s.scatter(.008, .159, 'Plate_light', 4, .69, 1.43)
        s.hit(.174, 'Wood_light', .72, 1.29)
        if name=='shell':
            s.hit(.092,'Plate_heavy', .87, .93)
    elif name=='beetle':
        s.noise(.013, .48, 540, 3630, .45, .36, 1.31, 69)
        s.tone(.019, .53, 161, .58, 236, .106, 1.6)
    elif name=='nibble':
        for i, at in enumerate([.008, .16, .346]):
            s.rustle(at, .13, .47)
            s.hit(at, 'footstep_grass', .52, 1.44, i)
    elif name=='shear':
        s.hit(0, 'cloth'+str(3+s.v), .76, 1.12)
        s.hit(.026, 'metalLatch', .66, 1.36)
        s.hit(.09+s.v*.07, 'metalClick', .42, 1.25+s.v*.12)
    else:
        raise KeyError(name)
    return -19.7 if name in ('shell','shear') else -21.4


def hunter(s, name):
    if name in ('cap','spore'):
        s.noise(.011,.59,380,2950,.67,.71 if name=='cap' else .074)
        s.liquid(.035,.44,.41,False,280 if name=='cap' else 581)
        if name=='spore':
            s.thump(.004,.84,140)
            s.rustle(.021,.52,.51)
    elif name=='skitter':
        for i, at in enumerate([.003,.091,.23]):
            s.noise(at,.17,990,4800,.52,.17,1.76,49)
            s.hit(at,'Plate_light',.49,1.28,i)
    elif name=='slate':
        s.hit(.001,'Mining',.83,.67)
        s.thump(0,.86,117)
        s.scatter(.019,.29,'Mining',7,.53)
    elif name=='thorn':
        s.air(.002,.25,.62)
        s.hit(.054,'Wood_light',.89,1.23)
        s.liquid(.076,.19,.45)
    elif name=='wraith':
        s.voice(.008,.76,379,.41,.18,1.3)
        s.crystal(.023,.91,720,.51)
        s.crystal(.121,.89,756,.37)
    else:
        raise KeyError(name)
    return -16.6 if name in ('slate','spore') else -18.7


RENDER = {'ambient':ambient, 'fig_cicada':ambient, 'workshop':workshop, 'material':material,
          'golem':forge, 'stag':crown, 'gear':interactions, 'fluid':interactions,
          'guide':interactions, 'grove':grove, 'animal':animals, 'hunter':hunter}


def events():
    for event, spec in json.loads((ASSETS/'sounds.json').read_text(encoding='utf-8')).items():
        group, _, name = event.partition('.')
        if group not in RENDER:
            continue
        for variant, ref in enumerate(spec['sounds']):
            ref = ref if isinstance(ref, str) else ref['name']
            file = Path(ref.removeprefix('pyrion:')+'.ogg')
            folder = 'highwood' if group == 'fig_cicada' else group
            if file.parent != Path(folder):
                raise ValueError(f'Unexpected sound path {ref} for {event}')
            yield group, name, variant, file


def render():
    manifest = {}
    for group, name, variant, file in events():
        scene = Scene(file.as_posix(), variant, sf.info(ASSETS/'sounds'/file).duration)
        level = RENDER[group](scene, name)
        if group=='ambient' and name in ('glowroot_grotto','underriver','hanging_forest'):
            scene.space(1.72, .49)
        elif group in ('golem','stag','hunter','grove','ambient'):
            scene.space(.83, .25 if name!='echo' else .43)
        else:
            scene.space(.31, .092)
        x = scene.master(level, -3.7 if group in ('golem','stag','workshop') else -5.1)
        target = ROOT/'staged'/file
        target.parent.mkdir(parents=True, exist_ok=True)
        sf.write(target, x, RATE, subtype='VORBIS', compression_level=.48)
        manifest[file.as_posix()] = sorted(set(scene.used))
    (ROOT/'samples.json').write_text(json.dumps(manifest, indent=2), encoding='utf-8')
    print('Rendered',len(manifest),'effects')


if __name__ == '__main__':
    render()
