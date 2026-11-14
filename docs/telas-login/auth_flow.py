import sys
from playwright.sync_api import sync_playwright
AXE=open('/home/claude/axe/node_modules/axe-core/axe.min.js').read()
URL="http://127.0.0.1:8765/"
ok=True
def check(c,msg):
    global ok
    print(("OK   " if c else "FALHA"),msg); ok = ok and c
def axe(pg,label):
    pg.add_script_tag(content=AXE)
    r=pg.evaluate("""async()=>{const r=await axe.run(document,{runOnly:{type:'tag',values:['wcag2a','wcag2aa','wcag21a','wcag21aa','wcag22aa','best-practice']}});
      return r.violations.map(v=>v.id+': '+v.nodes.map(n=>n.target.join(' ')).join(' | '))}""")
    check(not r, f"axe sem violações em '{label}' {r}")
with sync_playwright() as p:
    b=p.chromium.launch(executable_path="/usr/bin/google-chrome",args=["--no-sandbox"])
    pg=b.new_page(viewport={"width":1000,"height":900}); pg.goto(URL); pg.wait_for_load_state("networkidle")
    check(pg.is_visible("#form-auth") and not pg.is_visible("#area-app"), "sem sessão: só o login aparece")
    check(not pg.is_visible("#sair"), "botão Sair escondido sem sessão")
    pg.screenshot(path="shots_auth/01-login.png")
    axe(pg,'login')
    # campos vazios
    pg.click("#auth-enviar"); check("e-mail" in pg.inner_text("#auth-erro").lower(), "e-mail vazio mostra erro")
    check(pg.evaluate("document.activeElement.id")=="auth-email","foco vai para o e-mail")
    # senha errada
    pg.fill("#auth-email","ana@exemplo.com"); pg.fill("#auth-senha","errada-123"); pg.click("#auth-enviar")
    pg.wait_for_function("document.querySelector('#auth-erro').textContent.includes('incorretos')")
    check(pg.get_attribute("#auth-erro","role")=="alert","erro de login com role=alert")
    pg.screenshot(path="shots_auth/02-login-erro.png")
    # cadastro
    pg.click("#auth-troca"); check(pg.is_visible("#auth-nome"),"modo cadastro mostra o nome")
    pg.screenshot(path="shots_auth/03-cadastro.png"); axe(pg,'cadastro')
    pg.fill("#auth-nome","Ana Souza"); pg.fill("#auth-email","existe@exemplo.com"); pg.fill("#auth-senha","senha-segura-123"); pg.click("#auth-enviar")
    pg.wait_for_function("document.querySelector('#auth-erro').textContent.includes('Já existe')")
    check(True,"e-mail repetido (409) mostra mensagem")
    pg.fill("#auth-senha","curta"); pg.click("#auth-enviar")
    check("8 a 72" in pg.inner_text("#auth-erro"),"senha curta bloqueada no cliente")
    pg.fill("#auth-email","ana@exemplo.com"); pg.fill("#auth-senha","senha-segura-123"); pg.click("#auth-enviar")
    pg.wait_for_selector("#area-app:not([hidden])")
    check(pg.is_visible("#sair") and "Ana Souza" in pg.inner_text("#sessao-nome"),"cadastro entra direto e mostra o nome")
    check(pg.evaluate("sessionStorage.getItem('pixseguro.token')")=="token-valido","token guardado em sessionStorage")
    check(not pg.is_visible("#form-auth"),"login some depois de entrar")
    pg.screenshot(path="shots_auth/04-logada.png"); axe(pg,'logada')
    # análise com token
    pg.set_input_files("#arquivo","/tmp/print-golpe.png"); pg.click("#analisar-print"); pg.wait_for_selector(".resultado")
    check(True,"análise funciona com o token no cabeçalho")
    # recarregar mantém sessão
    pg.reload(); pg.wait_for_load_state("networkidle")
    check(pg.is_visible("#area-app") and pg.is_visible("#sair"),"recarregar a página mantém a sessão")
    # sair
    pg.click("#sair"); check(pg.is_visible("#form-auth") and not pg.is_visible("#area-app"),"Sair volta ao login")
    check(pg.evaluate("sessionStorage.getItem('pixseguro.token')") is None,"token apagado ao sair")
    check(pg.evaluate("document.activeElement.id")=="auth-email","foco volta ao e-mail ao sair")
    # sessão expirada (401 da API)
    pg.fill("#auth-email","expira@exemplo.com"); pg.fill("#auth-senha","senha-segura-123"); pg.click("#auth-enviar")
    pg.wait_for_selector("#area-app:not([hidden])")
    pg.click("#aba-texto"); pg.fill("#texto","oi"); pg.click("#analisar-texto")
    pg.wait_for_selector("#form-auth:visible")
    check("expirou" in pg.inner_text("#auth-erro"),"401 da API leva ao login com aviso de sessão expirada")
    pg.screenshot(path="shots_auth/05-sessao-expirada.png")
    # teclado: Enter envia
    pg.fill("#auth-senha","senha-segura-123"); pg.press("#auth-senha","Enter"); pg.wait_for_selector("#area-app:not([hidden])")
    check(True,"Enter no campo de senha envia o formulário")
    # celular
    pg.set_viewport_size({"width":375,"height":780}); pg.click("#sair"); pg.screenshot(path="shots_auth/06-login-celular.png")
    over=pg.evaluate("document.documentElement.scrollWidth>document.documentElement.clientWidth")
    check(not over,"sem rolagem horizontal em 375 px")
    b.close()
print("RESULTADO:", "TUDO OK" if ok else "HÁ FALHAS"); sys.exit(0 if ok else 1)
