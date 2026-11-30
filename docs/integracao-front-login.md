# Integração do front com o login

Os usuários ficam no PostgreSQL, na tabela `users`. O login é por e-mail e senha (hash BCrypt). Os papéis são `ADMIN` e `PROFESSOR`.

Base URL: `http://localhost:8080`. O CORS libera só `http://localhost:5173`, a porta do Vite.

## Cadastro

`POST /users`, rota pública. Quem se cadastra vira sempre `PROFESSOR`.

```json
{ "name": "Ana Souza", "email": "ana@email.com", "password": "123" }
```

Resposta `201`:

```json
{ "id": 4, "name": "Ana Souza", "email": "ana@email.com", "role": "PROFESSOR" }
```

Campo vazio devolve `400`. E-mail repetido, em qualquer caixa, devolve `409`.

## Login

`POST /login`, rota pública. O campo se chama `username`, mas o valor é o e-mail.

```json
{ "username": "ana@email.com", "password": "123" }
```

Resposta `200`:

```json
{ "message": "Login realizado com sucesso", "username": "ana@email.com", "role": "ROLE_PROFESSOR" }
```

`role` vem como `ROLE_ADMIN` ou `ROLE_PROFESSOR`. Senha errada devolve `401`.

## Rotas protegidas

Não há token. A API é sem estado e usa HTTP Basic: o front manda e-mail e senha em toda chamada.

```
Authorization: Basic base64(email:senha)
```

Com Axios, é o que `src/api/http.js` já faz:

```javascript
api.interceptors.request.use((config) => {
  const username = getUsername()
  if (username) {
    config.auth = { username, password: getPassword() ?? '' }
  }
  return config
})
```

Rotas públicas: `POST /login`, `POST /users` e `GET /appointments/public`. O resto exige login.

## Erros

Todo erro volta como `{ "message": "..." }`. O front mostra essa mensagem.

| Status | Quando |
|---|---|
| 400 | Dado inválido ou faltando |
| 401 | Sem login ou senha errada |
| 403 | Papel sem permissão (ex.: PROFESSOR chamando rota de ADMIN) |
| 404 | Registro não encontrado ou de outro ADMIN |
| 409 | Conflito de horário ou e-mail repetido |

## Produção

O HTTP Basic manda a senha em cada chamada. Em produção a API precisa rodar só em HTTPS.
