import json, sys
from playwright.sync_api import sync_playwright
AXE=open('/home/claude/axe/node_modules/axe-core/axe.min.js').read()
URL="http://127.0.0.1:8765/"
def run(pg,label):
    pg.add_script_tag(content=AXE)
    r=pg.evaluate("""async()=>{const r=await axe.run(document,{runOnly:{type:'tag',values:['wcag2a','wcag2aa','wcag21a','wcag21aa','wcag22aa','best-practice']}});
      return {violations:r.violations.map(v=>({id:v.id,impact:v.impact,help:v.help,nodes:v.nodes.map(n=>n.target.join(' ')).slice(0,4)})),passes:r.passes.length,incomplete:r.incomplete.map(v=>v.id)}}""")
    print(f'== {label}: {len(r["violations"])} violações, {r["passes"]} regras ok, incompletas={r["incomplete"]}')
    for v in r['violations']: print('  -',v['impact'],v['id'],'|',v['help'],'|',v['nodes'])
    return r
with sync_playwright() as p:
    b=p.chromium.launch(executable_path="/usr/bin/google-chrome",args=["--no-sandbox"])
    pg=b.new_page(viewport={"width":1000,"height":900}); pg.goto(URL); pg.wait_for_load_state("networkidle")
    run(pg,'estado inicial')
    pg.set_input_files("#arquivo","/tmp/print-golpe.png"); pg.click("#analisar-print"); pg.wait_for_selector(".resultado"); pg.wait_for_timeout(500)
    run(pg,'resultado ALTO')
    pg.click("#remover"); pg.set_input_files("#arquivo","/tmp/print-normal.png"); pg.click("#analisar-print"); pg.wait_for_selector(".resultado--BAIXO"); pg.wait_for_timeout(500)
    run(pg,'resultado BAIXO')
    pg.click("#remover"); pg.set_input_files("#arquivo","/tmp/print-indisponivel.png"); pg.click("#analisar-print"); pg.wait_for_selector(".erro"); pg.wait_for_timeout(300)
    run(pg,'erro 503')
    pg.click("#aba-texto"); run(pg,'aba texto')
    b.close()
