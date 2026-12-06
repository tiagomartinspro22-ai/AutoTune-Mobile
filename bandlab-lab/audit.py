#!/usr/bin/env python3
"""Read-only local XAPK inventory and selected DEX signatures."""
import argparse, io, json, struct, zipfile

def methods(d):
    if not d.startswith(b'dex\n'): return []
    u=lambda o:struct.unpack_from('<I',d,o)[0]
    h=lambda o:struct.unpack_from('<H',d,o)[0]
    sn,so,tn,to,pn,po,fn,fo,mn,mo=struct.unpack_from('<10I',d,56)
    def s(i):
        p=u(so+4*i)
        while d[p]&128: p+=1
        p+=1
        return d[p:d.index(b'\0',p)].decode('utf-8','replace')
    def typ(i): return s(u(to+4*i))
    result=[]
    for i in range(mn):
        off=mo+8*i; cls,proto,name=struct.unpack_from('<HHI',d,off)
        c=typ(cls)
        if 'com/bandlab/audiocore/generated/' not in c or not any(x in c for x in ('CppMixHandler;','CppLiveEffectChain;','CppAutoPitchStatics;','CppAutoPitch;')):continue
        n=s(name)
        if not any(x in n.lower() for x in ('autopitch','replaceeffect','createdata','getsupported','audioinput','audiooutput','native')):continue
        p=po+12*proto; ret=typ(u(p+4)); a=u(p+8)
        args=[typ(h(a+4+2*k)) for k in range(u(a))] if a else []
        result.append(f'{c}->{n}({", ".join(args)}) : {ret}')
    return sorted(set(result))

def inspect(path):
    result={'splits':[], 'abis':[], 'interfaces':[]}
    with zipfile.ZipFile(path) as x:
        m=json.loads(x.read('manifest.json'));result['package']=m.get('package_name');result['version']=m.get('version_name')
        for name in x.namelist():
            if not name.endswith('.apk'):continue
            with zipfile.ZipFile(io.BytesIO(x.read(name))) as a:
                libs=[n for n in a.namelist() if n.startswith('lib/') and n.endswith('.so')]
                result['splits'].append({'file':name,'native_libraries':len(libs)})
                result['abis'] += [n.split('/')[1] for n in libs]
                for n in a.namelist():
                    if n.startswith('classes') and n.endswith('.dex'): result['interfaces']+=methods(a.read(n))
    result['abis']=sorted(set(result['abis']));result['interfaces']=sorted(set(result['interfaces']))
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('xapk');args=p.parse_args();print(json.dumps(inspect(args.xapk),indent=2,ensure_ascii=False))
