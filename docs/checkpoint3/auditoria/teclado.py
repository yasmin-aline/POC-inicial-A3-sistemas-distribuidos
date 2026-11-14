from playwright.sync_api import sync_playwright
URL="http://127.0.0.1:8765/"
res=[]
def ok(n,c): res.append((n,bool(c))); print(('OK    ' if c else 'FALHA ')+n)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path="/usr/bin/google-chrome",args=["--no-sandbox"])
    pg=b.new_page(viewport={"width":1000,"height":900}); pg.goto(URL); pg.wait_for_load_state("networkidle")
    # 1. skip link é o primeiro foco e leva ao conteúdo
    pg.keyboard.press("Tab"); ok("1º Tab foca o link 'Pular para o conteúdo'", pg.evaluate("document.activeElement.className")=="pular")
    pg.keyboard.press("Enter"); ok("Enter no link leva o foco ao conteúdo principal", pg.evaluate("document.activeElement.id")=="conteudo")
    # 2. ordem de tabulação até o botão de escolher
    seq=[]
    for _ in range(6):
        pg.keyboard.press("Tab"); seq.append(pg.evaluate("document.activeElement.id||document.activeElement.className||document.activeElement.tagName"))
    print('   ordem de foco:',seq)
    ok("Abas e botão 'Escolher imagem' são alcançáveis pelo teclado", 'aba-print' in seq and 'escolher' in seq)
    # 3. foco visível com contraste: outline-color
    pg.focus("#escolher"); cor=pg.evaluate("getComputedStyle(document.activeElement).outlineColor"); larg=pg.evaluate("getComputedStyle(document.activeElement).outlineWidth")
    ok(f"Foco visível ({larg}, {cor})", larg=="3px" and cor=="rgb(14, 107, 99)")
    # 4. setas trocam de aba
    pg.focus("#aba-print"); pg.keyboard.press("ArrowRight"); ok("Seta → move para a aba 'Colar texto'", pg.get_attribute("#aba-texto","aria-selected")=="true" and pg.evaluate("document.activeElement.id")=="aba-texto")
    pg.keyboard.press("Home"); ok("Home volta para 'Enviar print'", pg.get_attribute("#aba-print","aria-selected")=="true")
    # 5. fluxo completo só com teclado (arquivo definido via input) e foco no resultado
    pg.set_input_files("#arquivo","/tmp/print-golpe.png")
    ok("Alt da prévia descreve a imagem", "print-golpe.png" in (pg.get_attribute("#previa","alt") or ""))
    pg.focus("#analisar-print"); pg.keyboard.press("Enter")
    pg.wait_for_selector(".resultado"); pg.wait_for_timeout(400)
    ok("Após analisar, o foco vai para o título do resultado", pg.evaluate("document.activeElement.className")=="resultado__titulo")
    ok("Leitor de tela recebe o anúncio do resultado", "Análise concluída" in pg.inner_text("#status"))
    ok("Botão volta ao rótulo original e sem aria-busy", pg.inner_text("#analisar-print")=="Analisar print" and pg.get_attribute("#analisar-print","aria-busy") is None)
    # 6. erro 503 recebe foco e role=alert
    pg.click("#remover"); ok("Trocar imagem devolve o foco ao botão 'Escolher imagem'", pg.evaluate("document.activeElement.id")=="escolher")
    pg.set_input_files("#arquivo","/tmp/print-indisponivel.png"); pg.click("#analisar-print"); pg.wait_for_selector(".erro"); pg.wait_for_timeout(300)
    ok("Erro tem role=alert e recebe foco", pg.get_attribute(".erro","role")=="alert" and pg.evaluate("document.activeElement.className.includes('erro')"))
    # 7. formato inválido bloqueado no cliente
    import os; open('/tmp/x.gif','wb').write(b'GIF89a')
    pg.click("#remover"); pg.set_input_files("#arquivo",{"name":"x.gif","mimeType":"image/gif","buffer":b"GIF89a"}); pg.wait_for_selector(".erro")
    ok("GIF é recusado com mensagem clara", "PNG, JPEG ou WEBP" in pg.inner_text(".erro"))
    # 8. alvo de toque >= 44px
    pg.reload(); pg.wait_for_load_state("networkidle")
    small=[]
    for sel in ["#aba-print","#aba-texto","#escolher",".topo__link"]:
        h=pg.evaluate(f"document.querySelector('{sel}').getBoundingClientRect().height")
        if h<44: small.append((sel,round(h)))
    ok(f"Alvos de toque com pelo menos 44px de altura {small if small else ''}", not small)
    # 9. reflow: 320px de largura (equivale a 400% de zoom em 1280px) sem rolagem horizontal
    for w in (320,360):
        m=b.new_page(viewport={"width":w,"height":700}); m.goto(URL); m.wait_for_load_state("networkidle")
        m.set_input_files("#arquivo","/tmp/print-golpe.png"); m.click("#analisar-print"); m.wait_for_selector(".resultado")
        ok(f"Sem rolagem horizontal em {w}px (reflow)", m.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth"))
        m.close()
    # 10. zoom de texto 200%
    z=b.new_page(viewport={"width":1280,"height":800}); z.goto(URL); z.add_style_tag(content="html{font-size:200%}"); z.wait_for_timeout(200)
    ok("Texto a 200% sem rolagem horizontal", z.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth"))
    # 11. movimento reduzido
    r=b.new_context(reduced_motion="reduce").new_page(); r.goto(URL); r.wait_for_timeout(100)
    ok("prefers-reduced-motion respeitado (sem transições)", r.evaluate("getComputedStyle(document.querySelector('.botao')).transitionDuration")in("0s","0.001s"))
    b.close()
print(f"\n{sum(1 for _,c in res if c)}/{len(res)} verificações passaram")
