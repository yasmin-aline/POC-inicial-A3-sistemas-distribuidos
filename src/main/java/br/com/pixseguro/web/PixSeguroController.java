package br.com.pixseguro.web;

import br.com.pixseguro.service.AnaliseImagemService;
import br.com.pixseguro.service.AnaliseMensagemService;
import br.com.pixseguro.service.AutodiagnosticoService;
import br.com.pixseguro.service.CenarioPixDemoService;
import br.com.pixseguro.service.ChaveService;
import br.com.pixseguro.service.DecisaoService;
import br.com.pixseguro.service.DossieService;
import br.com.pixseguro.web.DossieDtos.DossieResponse;
import br.com.pixseguro.service.DenunciaService;
import br.com.pixseguro.service.PixPreflightService;
import br.com.pixseguro.web.Dtos.AnaliseImagemResponse;
import br.com.pixseguro.web.Dtos.AnaliseMensagemRequest;
import br.com.pixseguro.web.Dtos.AnaliseMensagemResponse;
import br.com.pixseguro.web.Dtos.AutodiagnosticoRequest;
import br.com.pixseguro.web.Dtos.AutodiagnosticoResponse;
import br.com.pixseguro.web.Dtos.CenarioDemo;
import br.com.pixseguro.web.Dtos.ConsultaChaveRequest;
import br.com.pixseguro.web.Dtos.ConsultaChaveResponse;
import br.com.pixseguro.web.Dtos.DecisaoRequest;
import br.com.pixseguro.web.Dtos.DecisaoResponse;
import br.com.pixseguro.web.Dtos.DenunciaRequest;
import br.com.pixseguro.web.Dtos.DenunciaResponse;
import br.com.pixseguro.web.Dtos.Pergunta;
import br.com.pixseguro.web.Dtos.PreflightPixRequest;
import br.com.pixseguro.web.Dtos.PreflightPixResponse;
import br.com.pixseguro.security.UsuarioAtual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class PixSeguroController {

    private final ChaveService chaveService;
    private final AnaliseMensagemService analiseService;
    private final AnaliseImagemService analiseImagemService;
    private final AutodiagnosticoService autodiagnosticoService;
    private final DecisaoService decisaoService;
    private final DenunciaService denunciaService;
    private final PixPreflightService preflightService;
    private final CenarioPixDemoService cenarioService;
    private final DossieService dossieService;

    public PixSeguroController(ChaveService chaveService, AnaliseMensagemService analiseService,
                               AnaliseImagemService analiseImagemService,
                               AutodiagnosticoService autodiagnosticoService, DecisaoService decisaoService,
                               DenunciaService denunciaService, PixPreflightService preflightService,
                               CenarioPixDemoService cenarioService, DossieService dossieService) {
        this.chaveService = chaveService;
        this.analiseService = analiseService;
        this.analiseImagemService = analiseImagemService;
        this.autodiagnosticoService = autodiagnosticoService;
        this.decisaoService = decisaoService;
        this.denunciaService = denunciaService;
        this.preflightService = preflightService;
        this.cenarioService = cenarioService;
        this.dossieService = dossieService;
    }

    @PostMapping("/chaves/consulta")
    public ConsultaChaveResponse consultarChave(@Valid @RequestBody ConsultaChaveRequest req) {
        return chaveService.consultar(req.chave());
    }

    @PostMapping("/mensagens/analise")
    public AnaliseMensagemResponse analisarMensagem(@Valid @RequestBody AnaliseMensagemRequest req) {
        return analiseService.analisar(req.texto());
    }

    @Operation(summary = "Analisa um print de conversa (PNG/JPEG/WEBP, até 5 MB). A imagem não é armazenada.")
    @PostMapping(value = "/mensagens/analise-imagem", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnaliseImagemResponse analisarImagem(@RequestPart("imagem") MultipartFile imagem) {
        return analiseImagemService.analisar(imagem);
    }

    @Operation(summary = "Monta o dossiê para contestar um Pix de golpe (MED). De 1 a 3 prints; nada é armazenado.")
    @PostMapping(value = "/dossie", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DossieResponse montarDossie(
            @RequestPart(value = "imagens", required = false) List<MultipartFile> imagens,
            @RequestParam(value = "dataDoPix", required = false) String dataDoPix,
            @RequestParam(value = "valor", required = false) String valor) {
        return dossieService.montar(imagens, dataDoPix, valor);
    }

    @GetMapping("/autodiagnostico/perguntas")
    public List<Pergunta> perguntas() {
        return autodiagnosticoService.perguntas();
    }

    @PostMapping("/autodiagnostico")
    public AutodiagnosticoResponse autodiagnostico(@Valid @RequestBody AutodiagnosticoRequest req) {
        return autodiagnosticoService.avaliar(req.respostas());
    }

    @PostMapping("/decisao")
    public DecisaoResponse decisao(@Valid @RequestBody DecisaoRequest req) {
        return decisaoService.decidir(req.risco(), req.confirmacao());
    }

    @PostMapping("/denuncias")
    public DenunciaResponse denunciar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DenunciaRequest req) {
        return denunciaService.denunciar(req, UsuarioAtual.id(jwt));
    }

    @Operation(summary = "Lista cenários sintéticos pré-carregados por migrations")
    @GetMapping("/sandbox/pix/cenarios")
    public List<CenarioDemo> cenariosDemo() {
        return cenarioService.listar();
    }

    @Operation(summary = "Simula a análise antes da confirmação; não faz Pix nem bloqueia transação real")
    @PostMapping("/sandbox/pix/preflight")
    public PreflightPixResponse preflightPix(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody PreflightPixRequest req) {
        return preflightService.analisar(req, UsuarioAtual.id(jwt));
    }
}
