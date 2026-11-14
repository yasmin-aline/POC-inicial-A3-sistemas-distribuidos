def lum(h):
    h=h.lstrip('#'); r,g,b=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    f=lambda c: c/12.92 if c<=0.03928 else ((c+0.055)/1.055)**2.4
    return 0.2126*f(r)+0.7152*f(g)+0.0722*f(b)
def cr(a,b):
    la,lb=lum(a),lum(b); hi,lo=max(la,lb),min(la,lb); return (hi+0.05)/(lo+0.05)
pares=[
 ('Texto principal','#14262a','#ffffff','texto',4.5),
 ('Texto principal sobre fundo da página','#14262a','#f4f7f6','texto',4.5),
 ('Texto secundário','#4a5f63','#ffffff','texto',4.5),
 ('Texto secundário sobre fundo da página','#4a5f63','#f4f7f6','texto',4.5),
 ('Aba inativa (texto secundário)','#4a5f63','#fafcfb','texto',4.5),
 ('Aba ativa / link (verde-marca)','#0e6b63','#ffffff','texto',4.5),
 ('Botão: texto branco','#ffffff','#0e6b63','texto',4.5),
 ('Botão ao passar o mouse','#ffffff','#0a4f49','texto',4.5),
 ('Cabeçalho: marca','#ffffff','#0a4f49','texto',4.5),
 ('Cabeçalho: link','#cfeae6','#0a4f49','texto',4.5),
 ('Risco BAIXO (texto)','#1d7a3e','#e6f4ea','texto',4.5),
 ('Risco MÉDIO (texto)','#8a5a00','#fff3d6','texto',4.5),
 ('Risco ALTO (texto)','#b3261e','#fde8e6','texto',4.5),
 ('Próximo passo','#0a4f49','#e3f3f1','texto',4.5),
 ('Erro','#6e1510','#fde8e6','texto',4.5),
 ('Aviso informativo','#5e3d00','#fff3d6','texto',4.5),
 ('Ícone do selo BAIXO (branco)','#ffffff','#1d7a3e','ícone',3),
 ('Ícone do selo MÉDIO (branco)','#ffffff','#8a5a00','ícone',3),
 ('Ícone do selo ALTO (branco)','#ffffff','#b3261e','ícone',3),
 ('Borda da área de envio (antes)','#9dbcb8','#fafcfb','borda',3),
 ('Borda da área de envio (depois)','#5f8a85','#fafcfb','borda',3),
 ('Foco (antes)','#5ab3a9','#ffffff','foco',3),
 ('Foco (depois)','#0e6b63','#ffffff','foco',3),
 ('Foco no cabeçalho escuro','#ffffff','#0a4f49','foco',3),
]
if __name__=='__main__':
    for n,a,b,t,m in pares:
        c=cr(a,b); print(f'{n:45s} {a} / {b}  {c:5.2f}:1  mín {m}  {"OK" if c>=m else "FALHA"}')
