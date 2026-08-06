# Integração Frontend — Rota de Login

Guia de como o frontend deve se comunicar com a autenticação do backend (Spring Security + usuários em memória).

---

## Base URL

```
http://localhost:8080
```

---

## Login

### Endpoint

| Método | Rota | Autenticação |
|--------|------|--------------|
| `POST` | `/login` | **Pública** (não precisa de token/credencial) |

URL completa: `http://localhost:8080/login`

### Headers

```
Content-Type: application/json
```

### Body (request)

```json
{
  "username": "admin",
  "password": "123456"
}
```

| Campo | Tipo | Obrigatório | Descrição |
|-------|------|-------------|-----------|
| `username` | `string` | Sim | Nome do usuário |
| `password` | `string` | Sim | Senha do usuário |

### Resposta de sucesso — `200 OK`

```json
{
  "message": "Login realizado com sucesso",
  "username": "admin",
  "role": "ROLE_ADMIN"
}
```

| Campo | Tipo | Descrição |
|-------|------|-----------|
| `message` | `string` | Mensagem de confirmação |
| `username` | `string` | Usuário autenticado |
| `role` | `string` | Perfil (`ROLE_ADMIN` ou `ROLE_USER`) |

### Resposta de erro — credenciais inválidas

Status típico: `401 Unauthorized` (quando usuário ou senha estão errados).

---

## Usuários mockados (em memória)

| Username | Senha | Role |
|----------|-------|------|
| `admin` | `123456` | `ROLE_ADMIN` |
| `user` | `123456` | `ROLE_USER` |

> Esses usuários **não** vêm do banco PostgreSQL. São fixos na configuração do Spring Security.

---

## Exemplos no frontend

### Fetch (JavaScript / TypeScript)

```javascript
async function login(username, password) {
  const response = await fetch("http://localhost:8080/login", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ username, password }),
  });

  if (!response.ok) {
    throw new Error("Usuário ou senha inválidos");
  }

  const data = await response.json();
  // data = { message, username, role }

  // Exemplo: guardar no localStorage para uso na sessão do front
  localStorage.setItem("username", data.username);
  localStorage.setItem("role", data.role);

  return data;
}
```

### Axios

```javascript
import axios from "axios";

async function login(username, password) {
  const { data } = await axios.post("http://localhost:8080/login", {
    username,
    password,
  });

  localStorage.setItem("username", data.username);
  localStorage.setItem("role", data.role);

  return data;
}
```

### React (exemplo de formulário)

```jsx
import { useState } from "react";

function LoginPage() {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  async function handleSubmit(e) {
    e.preventDefault();
    setError("");

    try {
      const response = await fetch("http://localhost:8080/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password }),
      });

      if (!response.ok) {
        setError("Usuário ou senha inválidos");
        return;
      }

      const data = await response.json();
      localStorage.setItem("username", data.username);
      localStorage.setItem("role", data.role);

      // redirecionar para a home / dashboard
      window.location.href = "/home";
    } catch {
      setError("Falha ao conectar com o servidor");
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      <input
        value={username}
        onChange={(e) => setUsername(e.target.value)}
        placeholder="Usuário"
      />
      <input
        type="password"
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        placeholder="Senha"
      />
      <button type="submit">Entrar</button>
      {error && <p>{error}</p>}
    </form>
  );
}
```

---

## Acessar rotas protegidas depois do login

As rotas de `/users` exigem autenticação. O backend está configurado com **HTTP Basic**.

Para chamar endpoints protegidos, envie o header `Authorization` com Basic Auth (usuário e senha em Base64):

```
Authorization: Basic base64(username:password)
```

### Exemplo com Fetch

```javascript
async function listUsers(username, password) {
  const credentials = btoa(`${username}:${password}`);

  const response = await fetch("http://localhost:8080/users/readAll", {
    method: "GET",
    headers: {
      Authorization: `Basic ${credentials}`,
    },
  });

  if (!response.ok) {
    throw new Error("Não autorizado");
  }

  return response.json();
}
```

### Exemplo com Axios

```javascript
import axios from "axios";

const api = axios.create({
  baseURL: "http://localhost:8080",
  auth: {
    username: "admin",
    password: "123456",
  },
});

// Depois:
const { data } = await api.get("/users/readAll");
```

---

## Fluxo resumido

```
1. Front envia POST /login com { username, password }
2. Back valida contra usuários em memória
3. Se OK → retorna 200 + { message, username, role }
4. Front guarda username/role (ex.: localStorage)
5. Para /users/... → envia Authorization: Basic ...
```

---

## Observações importantes

1. **Não há JWT** nesta versão. O login valida as credenciais e devolve username/role; as demais rotas usam HTTP Basic.
2. **CORS**: se o front rodar em outra origem (ex.: `http://localhost:3000`), o backend precisa liberar CORS. Sem isso, o navegador bloqueia a requisição.
3. Em produção, troque usuários mockados por banco de dados e considere JWT ou sessão.
4. Não envie senha em query string — sempre no body JSON via `POST`.
