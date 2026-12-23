"""Non-email staging smoke test; synthetic users are removed afterward."""
import json, secrets, uuid, urllib.request, urllib.error
from pathlib import Path
env=dict(x.split('=',1) for x in Path('.env').read_text().splitlines() if '=' in x and not x.startswith('#'))
base='http://127.0.0.1:18091'
anon=env['ANON_KEY']; admin=env['SERVICE_ROLE_KEY']
assert env['DISABLE_SIGNUP']=='true'
def req(path, method='GET', body=None, apikey=anon, bearer=None):
    headers={'apikey':apikey,'Authorization':'Bearer '+(bearer or apikey),'Content-Type':'application/json','Accept':'application/json'}
    if body is not None: headers['Prefer']='return=representation'
    r=urllib.request.Request(base+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
    try:
        with urllib.request.urlopen(r,timeout=20) as res:
            raw=res.read()
            return res.status,json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        return e.code,{}
def check(label, condition):
    print(label,'OK' if condition else 'FAIL',flush=True)
    if not condition: raise RuntimeError(label)
users=[]
try:
    code,_=req('/auth/v1/health'); check('Auth health',code==200)
    code,_=req('/rest/v1/question_bank_releases?select=id'); check('Public question bank readable',code==200)
    code,_=req('/rest/v1/bookmarks?select=id'); check('Anonymous private data blocked',code in (401,403))
    sessions=[]
    for name in ('A','B'):
        email='nm-stage-'+uuid.uuid4().hex+'@example.com'
        password=secrets.token_urlsafe(24)
        code,record=req('/auth/v1/admin/users','POST',{'email':email,'password':password,'email_confirm':True,'user_metadata':{'display_name':'آزمون '+name}},admin)
        uid=record.get('id') or record.get('user',{}).get('id')
        if uid: users.append(uid)
        check('Synthetic account '+name,code in (200,201) and bool(uid))
        code,r=req('/auth/v1/token?grant_type=password','POST',{'email':email,'password':password})
        token=r.get('access_token')
        check('Password sign-in '+name,code==200 and bool(token))
        sessions.append((uid,token))
    (a,at),(b,bt)=sessions
    code,r=req('/rest/v1/profiles?select=id',bearer=at)
    check('Profile trigger and owned rows',code==200 and len(r)==1 and r[0]['id']==a)
    code,_=req('/rest/v1/bookmarks','POST',{'user_id':a,'pack_id':'staging-only','question_id':1},bearer=at)
    check('Own bookmark write',code in (200,201))
    code,r=req('/rest/v1/bookmarks?select=user_id,pack_id',bearer=bt)
    check('User B cannot read A bookmark',code==200 and r==[])
    code,_=req('/rest/v1/bookmarks','POST',{'user_id':a,'pack_id':'staging-only','question_id':2},bearer=bt)
    check('Cross-account write blocked',code in (401,403))
    code,_=req('/rest/v1/purchase_entitlements','POST',{'user_id':a,'store':'bazaar','product_id':'staging-only','purchase_token_hash':'a'*64,'status':'active'},bearer=at)
    check('Client entitlement write blocked',code in (401,403))
finally:
    for uid in users:
        code,_=req('/auth/v1/admin/users/'+uid,'DELETE',apikey=admin)
        print('Remove synthetic test account:',code in (200,204),flush=True)
