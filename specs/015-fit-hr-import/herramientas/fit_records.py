"""Lector mínimo de FIT: mensajes 'record' (20) con timestamp(253), lat(0), lon(1), altitude(2/78), heart_rate(3), cadence(4), distance(5), speed(6/73)."""
import struct,sys,datetime as dt
FIT_EPOCH=631065600
def read(path):
    b=open(path,'rb').read()
    hsize=b[0]; dsize=struct.unpack('<I',b[4:8])[0]
    p=hsize; end=hsize+dsize
    defs={}; recs=[]; sessions=[]; last_ts=None
    while p<end:
        h=b[p]; p+=1
        if h&0x80:  # compressed timestamp
            lt=(h>>5)&3; off=h&0x1f
            d=defs[lt]; ts=None
            if last_ts is not None:
                ts=(last_ts&~0x1f)+off
                if off<(last_ts&0x1f): ts+=0x20
                last_ts=ts
            vals,p=parse(b,p,d)
            if ts is not None: vals[253]=ts
            emit(d,vals,recs,sessions); continue
        lt=h&0x0f
        if h&0x40:
            dev=h&0x20
            p+=1; arch=b[p]; p+=1
            e='<' if arch==0 else '>'
            gnum=struct.unpack(e+'H',b[p:p+2])[0]; p+=2
            n=b[p]; p+=1
            fields=[]
            for _ in range(n): fields.append((b[p],b[p+1],b[p+2])); p+=3
            devf=[]
            if dev:
                nd=b[p]; p+=1
                for _ in range(nd): devf.append((b[p],b[p+1],b[p+2])); p+=3
            defs[lt]=(gnum,e,fields,devf)
        else:
            d=defs[lt]
            vals,p=parse(b,p,d)
            if 253 in vals and vals[253] is not None: last_ts=vals[253]
            emit(d,vals,recs,sessions)
    return recs,sessions
FMT={0:'B',1:'b',2:'B',0x83:'h',0x84:'H',0x85:'i',0x86:'I',0x88:'f',0x89:'d',0x8b:'Q',0x8c:'Q',0x8e:'q',0x8f:'q',0x0a:'B',0x0d:'B',0x07:None}
INVALID={'B':0xff,'b':0x7f,'h':0x7fff,'H':0xffff,'i':0x7fffffff,'I':0xffffffff}
def parse(b,p,d):
    gnum,e,fields,devf=d; vals={}
    for num,size,bt in fields:
        raw=b[p:p+size]; p+=size
        f=FMT.get(bt)
        if f and struct.calcsize(f)==size:
            v=struct.unpack(e+f,raw)[0]
            if f in INVALID and v==INVALID[f]: v=None
            if num==1 and f=='b' and v is not None: v &= 0xff  # (lon es sint32; no aplica)
            vals[num]=v
    for _,size,_ in devf: p+=size
    return vals,p
def emit(d,vals,recs,sessions):
    if d[0]==20: recs.append(vals)
    elif d[0]==18: sessions.append(vals)
if __name__=='__main__':
    recs,ses=read(sys.argv[1])
    hr=[r for r in recs if r.get(3)]
    t0=recs[0][253]+FIT_EPOCH; t1=recs[-1][253]+FIT_EPOCH
    print('records',len(recs),'con pulso',len(hr))
    print('inicio',dt.datetime.fromtimestamp(t0),'fin',dt.datetime.fromtimestamp(t1))
    print('FC media',sum(r[3] for r in hr)/len(hr),'max',max(r[3] for r in hr))
    for s in ses: print('session', {k:s.get(k) for k in (2,7,8,9,16,17,18,19)})
