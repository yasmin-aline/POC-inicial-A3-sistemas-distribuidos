"""API simulada com o MESMO contrato do backend, só para tirar prints da tela (o backend Java não compila neste ambiente)."""
import json, mimetypes, os, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
STATIC="/home/claude/proj/POC-inicial-A3-sistemas-distribuidos-main/src/main/resources/static"

ALTO={"iaDisponivel":True,"motor":"GEMINI","textoExtraido":"Oi mãe, mudei de número. Salva esse novo, o outro celular quebrou.\nQuem é?\nSou eu, sua filha! Preciso de um favor urgente: tenho um boleto que vence hoje e não consigo acessar meu banco.\nFaz um Pix de R$ 4.500 pra essa chave? Te devolvo amanhã. Não liga agora, estou em reunião.",
 "risco":"ALTO","pontuacao":9,"sinais":["Diz ter trocado de número (golpe do falso parente)","Pressão de urgência (boleto vence hoje)","Pedido direto de dinheiro com valor alto","Pede para não ligar, o que evita a confirmação por voz"],
 "dica":"Não pague. Ligue para a pessoa em um número que você já conhecia antes de qualquer Pix.","proximoPasso":"NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL","imagemArmazenada":False,
 "aviso":"Análise feita por IA a partir do print; pode errar. Ausência de sinais não prova que o pagamento é seguro. A imagem foi processada em memória e não foi armazenada."}
BAIXO={"iaDisponivel":True,"motor":"GEMINI","textoExtraido":"Boa tarde! Seu pedido de sábado está pronto.\nÓtimo, passo aí às 17h. Pago na hora?\nPode pagar na retirada, no balcão mesmo.",
 "risco":"BAIXO","pontuacao":0,"sinais":[],"dica":"Não encontramos sinais comuns de golpe. Mesmo assim, confira o nome do recebedor antes de confirmar.",
 "proximoPasso":"SEGUIR_COM_PAGAMENTO_CONFERINDO_NOME","imagemArmazenada":False,
 "aviso":"Análise feita por IA a partir do print; pode errar. Ausência de sinais não prova que o pagamento é seguro. A imagem foi processada em memória e não foi armazenada."}
MEDIO=dict(BAIXO,risco="MEDIO",pontuacao=4,textoExtraido="Oi, tudo bem? Vi seu anúncio. Posso pagar adiantado pelo Pix e você manda o produto depois?",
 sinais=["Quer pagar adiantado e receber depois","Conversa com contato desconhecido"],dica="Desconfie. Confirme por outro canal antes de pagar e confira o nome do recebedor.",proximoPasso="NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL")
TEXTO={"iaDisponivel":False,"motor":"REGRAS","risco":"ALTO","pontuacao":8,"sinais":["Pressão de urgência","Diz ter trocado de número (golpe do falso parente)","Pedido direto de dinheiro"],
 "dica":"Não pague. Fale com a pessoa ou empresa por outro canal (ligação ou pessoalmente) e consulte a chave no Pix Seguro.","proximoPasso":"NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL","aviso":"Análise feita pelo motor de regras local. Configure GEMINI_API_KEY para habilitar o Gemini."}

class H(BaseHTTPRequestHandler):
    def log_message(self,*a): pass
    def send(self,code,obj):
        b=json.dumps(obj,ensure_ascii=False).encode(); self.send_response(code)
        self.send_header("Content-Type","application/json"); self.send_header("Content-Length",str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        p=self.path.split("?")[0]; p="/index.html" if p=="/" else p
        fp=os.path.join(STATIC,p.lstrip("/"))
        if not os.path.isfile(fp): return self.send(404,{"detail":"não encontrado"})
        b=open(fp,"rb").read(); self.send_response(200)
        self.send_header("Content-Type",(mimetypes.guess_type(fp)[0] or "application/octet-stream")+"; charset=utf-8"); self.send_header("Content-Length",str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_POST(self):
        n=int(self.headers.get("Content-Length",0)); body=self.rfile.read(n)
        if self.path=="/api/mensagens/analise": return self.send(200,TEXTO)
        if self.path=="/api/mensagens/analise-imagem":
            head=body[:400].decode("latin1")
            import time; time.sleep(0.8)
            if "indisponivel" in head: return self.send(503,{"detail":"Não foi possível ler o print agora. Cole o texto da mensagem para usar a análise local."})
            if "ilegivel" in head: return self.send(422,{"detail":"A imagem é uma foto de paisagem, sem conversa."})
            return self.send(200, MEDIO if "medio" in head else (BAIXO if "normal" in head else ALTO))
        self.send(404,{})
ThreadingHTTPServer(("127.0.0.1",int(sys.argv[1])),H).serve_forever()
