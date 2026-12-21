#!/usr/bin/env bash
# Check real contracts through the gateway and seeded accounts; no course/grade/review writes.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
bash scripts/verify-local-microservices.sh
bash scripts/verify-local-api-gateway.sh
bash scripts/verify-local-authentication.sh
python3 - <<'PY'
import os, json, urllib.request, urllib.error, http.cookiejar
base='http://127.0.0.1:8080'
origin='http://localhost:5173'
default=os.environ.get('LMS_DEMO_PASSWORD','SecureBank123!')
def request(client,path,body=None,status=200,expect_json=True):
    data=None if body is None else json.dumps(body).encode()
    req=urllib.request.Request(base+path,data=data,headers={'Origin':origin,'Content-Type':'application/json'})
    try:
        with client.open(req,timeout=30) as response:
            assert response.status==status,(path,response.status)
            raw=response.read()
            if not expect_json:
                return raw.decode('utf-8').strip()
            try:
                return json.loads(raw)
            except (ValueError, UnicodeError):
                raise SystemExit(f'FAIL: {path}: expected JSON response (received {len(raw)} bytes, HTTP {response.status}).') from None
    except urllib.error.HTTPError as exc:
        raise SystemExit(f'FAIL: {path}: HTTP {exc.code} (expected {status})') from None
    except (urllib.error.URLError, TimeoutError) as exc:
        raise SystemExit(f'FAIL: {path}: connection failed ({type(exc).__name__}).') from None
def login(role):
    jar=http.cookiejar.CookieJar()
    client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    clients.append(client)
    email=role+'@example.com'
    result=request(client,'/api/auth/login',{'email':email,'password':os.environ.get('LMS_'+role.upper()+'_PASSWORD',default)},expect_json=False)
    assert result==email,f'{role}: login did not return the expected account email.'
    assert {'access_token','refresh_token'} <= {cookie.name for cookie in jar},f'{role}: login cookies missing.'
    person=request(client,'/api/auth/me')
    assert person['role'].upper()==role.upper() and person['email']==email,f'{role}: authenticated profile mismatch.'
    print('PASS: Real seeded '+role+' login and authenticated profile.')
    return client
clients=[]
try:
    student=login('student')
    teacher=login('teacher')
    admin=login('admin')
    enrolled=request(student,'/api/classes/enrolled')
    published=[c for c in enrolled if c.get('courseStatus')=='PUBLISHED']
    assert published,'Seeded student has no published enrollment.'
    course=published[0]['id']
    status=request(student,f'/api/v1/courses/{course}/enrollments/me')
    assert status['enrollmentStatus'] in ('CONFIRMED','COMPLETED'),status
    modules=request(student,f'/api/v1/module3/courses/{course}/modules')
    assert modules['courseId']==course and modules['modules'],'Seeded modules missing.'
    assessments=request(student,f'/api/v1/courses/{course}/assessments')
    assert isinstance(assessments,dict)
    request(student,f'/api/v1/courses/{course}/content/progress')
    request(student,f'/api/reviews/{course}')
    request(student,'/api/notifications/unread-count')
    print('PASS: Seeded enrollment, published content, assessments, progress, reviews and notifications.')
    courses=request(teacher,'/api/classes/teaching')
    found=False
    for c in courses:
        if c.get('courseStatus')!='PUBLISHED':continue
        cid=c['id']
        data=request(teacher,f'/api/v1/courses/{cid}/assessments')
        if not data:continue
        aid=next(iter(data))
        roster=request(teacher,f'/api/v1/assessments/{aid}/students')
        if roster.get('students'):
            assert all(s.get('email') and s.get('name') for s in roster['students']),'Roster names/email missing'
            found=True
            break
    assert found,'No seeded instructor assessment roster was found.'
    print('PASS: Teacher assessment roster includes real learner names and emails.')
    metrics=request(admin,'/api/admin/dashboard')['metrics']
    assert isinstance(metrics['assessments'],int) and metrics['assessments']>0,metrics
    assert isinstance(metrics['enrollments'],int) and metrics['enrollments']>0,metrics
    print('PASS: Administrator reports live assessment and enrollment counts.')
finally:
    for client in clients:
        try:request(client,'/api/auth/logout',{},expect_json=False)
        except (Exception,SystemExit):pass
PY
echo "PASS: Integrated live gateway read checks."
