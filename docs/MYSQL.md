# Rodando com MySQL

O projeto usa **H2 em memória por padrão** (zero configuração, bom para testes) e **MySQL** quando você ativa o perfil `mysql`. O Flyway cria as tabelas sozinho nos dois casos (há uma pasta de migrations para cada banco em `src/main/resources/db/migration/`).

> Os testes (`mvn clean test`) sempre usam H2. Só a aplicação rodando usa o MySQL.

## Esqueci a senha do MySQL Workbench — o que faço?

O Workbench é só um cliente: a senha que ele pede é a do **servidor MySQL** instalado no seu computador (usuário `root`, geralmente). Não dá para "ver" a senha salva nele. Você tem três caminhos; o **A** é o mais rápido e não depende da senha antiga.

### Caminho A (recomendado): MySQL em Docker, sem usar a instalação antiga

Precisa do Docker Desktop. Na pasta do projeto:

```bash
docker compose up --build
```

Isso sobe um MySQL novo (usuário `pixseguro`, senha de desenvolvimento `pixseguro_dev`) **e** a aplicação em http://localhost:8080. Para usar o Workbench com ele, crie uma conexão nova com host `127.0.0.1`, porta `3306`, usuário `pixseguro` e a senha acima.

Se a porta 3306 já estiver ocupada pelo MySQL antigo do Windows, pare-o antes (`net stop MySQL80` num terminal como administrador) ou troque `"3306:3306"` por `"3307:3306"` no `docker-compose.yml` e use a porta 3307 no Workbench.

Para apagar tudo e começar de novo: `docker compose down -v`.

### Caminho B: redefinir a senha do `root` do MySQL instalado no Windows

É o procedimento oficial do manual do MySQL. Abra o **Prompt de Comando como administrador**. O nome do serviço costuma ser `MySQL80` (pode ser `MySQL84` ou outro; confira em "Serviços" do Windows).

1. Pare o serviço: `net stop MySQL80`
2. Crie o arquivo `C:\mysql-init.txt` com **uma linha** (troque a senha por uma sua):
   ```
   ALTER USER 'root'@'localhost' IDENTIFIED BY 'MinhaSenhaNova123';
   ```
3. Inicie o servidor lendo esse arquivo (ajuste a pasta da versão instalada):
   ```
   cd "C:\Program Files\MySQL\MySQL Server 8.0\bin"
   mysqld --init-file=C:\\mysql-init.txt --console
   ```
   Quando aparecer "ready for connections", a senha já mudou.
4. Pare esse servidor com `Ctrl+C`, **apague** o `C:\mysql-init.txt` e suba o serviço normal: `net start MySQL80`.
5. No Workbench, edite a conexão e use a senha nova.

Se o `mysqld` reclamar que a porta está em uso, o serviço não foi parado no passo 1.

### Caminho C: reinstalar o MySQL Server

Só se você não precisa de nenhum banco que já existe nele. Na instalação, anote a senha do `root`.

## Criar um usuário só para o projeto (boa prática)

Não use o `root` na aplicação. No Workbench (conectado como `root`), rode:

```sql
CREATE DATABASE IF NOT EXISTS pixseguro CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'pixseguro'@'localhost' IDENTIFIED BY 'troque-esta-senha';
GRANT ALL PRIVILEGES ON pixseguro.* TO 'pixseguro'@'localhost';
FLUSH PRIVILEGES;
```

## Rodar a aplicação com MySQL (fora do Docker)

Variáveis de ambiente (a senha **nunca** vai para o código nem para o GitHub):

| Variável | Valor |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `mysql` |
| `SPRING_DATASOURCE_USERNAME` | `pixseguro` |
| `SPRING_DATASOURCE_PASSWORD` | a senha do usuário acima |
| `JWT_SECRET` | uma frase com 32 ou mais caracteres (sem ela, a chave é aleatória e os logins caem a cada reinício) |
| `GEMINI_API_KEY` | sua chave da IA (opcional) |

**IntelliJ:** *Run > Edit Configurations > PixSeguroApplication > Environment variables* e cole tudo separado por `;`, por exemplo:
`SPRING_PROFILES_ACTIVE=mysql;SPRING_DATASOURCE_USERNAME=pixseguro;SPRING_DATASOURCE_PASSWORD=...;JWT_SECRET=...`

**Git Bash:**
```bash
export SPRING_PROFILES_ACTIVE=mysql
export SPRING_DATASOURCE_USERNAME=pixseguro
export SPRING_DATASOURCE_PASSWORD='sua-senha'
export JWT_SECRET='uma-frase-longa-com-32-ou-mais-caracteres'
mvn spring-boot:run
```

Na primeira subida, o Flyway cria as tabelas (`usuario`, `denuncia`, `pix_tentativa`, ...). No Workbench, atualize o esquema `pixseguro` e confira. Se aparecer `Access denied`, o usuário ou a senha estão errados; se aparecer `Unknown database`, rode o `CREATE DATABASE` acima.

## MySQL em nuvem (exigência do edital)

O perfil `mysql` aceita qualquer servidor: basta definir `SPRING_DATASOURCE_URL=jdbc:mysql://HOST:PORTA/BANCO?useUnicode=true&characterEncoding=UTF-8&connectionTimeZone=UTC` junto com usuário e senha. Confirme com a professora qual nuvem é aceita. Como o projeto também traz migrations para **PostgreSQL**, se o provedor escolhido só oferecer Postgres basta apontar `SPRING_DATASOURCE_URL` para `jdbc:postgresql://...`, sem mudar código.
