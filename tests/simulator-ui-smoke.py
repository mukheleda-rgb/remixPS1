from pathlib import Path
from playwright.sync_api import sync_playwright
import mimetypes
import os
import shutil
from urllib.parse import urlparse,unquote
root=(Path(__file__).resolve().parents[1]/'dist').resolve()
assert root.is_dir()
def route_local(route):
 u=urlparse(route.request.url)
 if u.hostname!='ps1.test':
  return route.abort()
 p=(root/unquote(u.path.lstrip('/'))).resolve()
 if not p.is_relative_to(root):return route.abort()
 if p.is_dir():p=p/'index.html'
 if not p.is_file():
  if route.request.resource_type=='document' and not u.path.startswith('/simulator/'):p=root/'index.html'
  else:return route.fulfill(status=404,body='not found')
 return route.fulfill(path=str(p),content_type=mimetypes.guess_type(p)[0] or 'application/octet-stream')
with sync_playwright() as pw:
 executable = os.environ.get('PS1_CHROME') or shutil.which('google-chrome')
 browser=pw.chromium.launch(executable_path=executable,headless=True,args=['--no-sandbox','--disable-dev-shm-usage'])
 ctx=browser.new_context(viewport={'width':412,'height':892}, locale='ar-IQ',service_workers='allow',is_mobile=True,has_touch=True)
  # Playwright's service_workers='block' injects a script into every frame,\n # which itself throws when reading Navigator.serviceWorker in our opaque sandbox.\n # Keep normal browser semantics; the test route rejects every external request.\n ctx.route('**/*',route_local)
 page=ctx.new_page()
 errors=[]
 page.on('pageerror',lambda e:errors.append(str(e)))
 page.goto('https://ps1.test/',wait_until='domcontentloaded')
 page.get_by_role('tab',name='المخططات',exact=True).or_(page.get_by_role('tab',name='Diagrams',exact=True)).click(timeout=20000)
 page.get_by_test_id('pumping-simulator-tab').click(timeout=10000)
 iframe=page.get_by_test_id('pumping-simulator-frame')
 assert iframe.get_attribute('sandbox')=='allow-scripts'
 frame=page.frame_locator('[data-testid="pumping-simulator-frame"]')
 frame.locator('#th').wait_for(state='visible',timeout=10000)
 before=frame.locator('#th').inner_text()
 frame.locator('#th').click(timeout=10000)
 after=frame.locator('#th').inner_text()
 assert before!=after,(before,after)
 page.get_by_test_id('pumping-simulator-wide').click()
 assert iframe.is_visible()
 page.get_by_test_id('pumping-simulator-wide').click()
 assert iframe.is_visible()
 page.get_by_role('button',name='الدليل الفني',exact=True).or_(page.get_by_role('button',name='Technical Guide',exact=True)).click()
 assert iframe.count()==0
 page.get_by_test_id('pumping-simulator-tab').click()
 frame.locator('#th').wait_for(state='visible')
 print('PASS: actual app tab, sandboxed local simulator, script theme toggle, wide mode, switching guide and simulator, no external network.')
 print('Page JS errors:',errors[:6])
 assert not errors,errors
 browser.close()
