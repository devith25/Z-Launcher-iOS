# Z Launcher iOS

Launcher para Android no estilo do iOS 18.

- Tela de Início com grade 4×6, Dock, pastas, widgets, modo edição (ícones tremendo) e arrastar e soltar
- Biblioteca de Apps, Visão Hoje e Busca (Spotlight com calculadora)
- Central de Controle e Central de Notificações (deslizando do topo, em qualquer app)
- Tela Bloqueada estilo iOS
- Ícones Claro, Escuro, Colorido e Grandes (Personalizar do iOS 18)
- App Ajustes no estilo do iOS
- Atualização pelo próprio app: Ajustes › Geral › Atualização de Software

## Instalar

Em [Releases](../../releases/latest) há duas edições:

| Edição | Arquivo | Como instalar |
|---|---|---|
| **Lite** | `ZLauncherIOS-Lite-vX.apk` | Direto pelo celular. Não usa Acessibilidade nem Acesso às Notificações. |
| **Completa** | `ZLauncherIOS-Completo-vX.apk` | Pelo computador com `adb install`. Inclui Central de Notificações, Tela Bloqueada e centrais em qualquer app. |

Por que a Completa vai pelo computador: o Google Play Protect bloqueia a instalação, por navegador, app de
mensagens ou gerenciador de arquivos, de apps de fora da Play Store que pedem Acessibilidade ou Acesso às
Notificações (proteção contra golpes). Instalações via `adb` não são afetadas.

```powershell
adb install ZLauncherIOS-Completo-vX.apk
```

Depois, em **Ajustes › Z Launcher**, ative o que a sua edição oferece.

## Segurança

- Sem acesso à internet além do GitHub (apenas para verificar e baixar atualizações, via HTTPS).
- O atualizador só instala um APK do próprio Z Launcher iOS, de versão maior e assinado com a mesma chave.
- Não lê o conteúdo das telas (`canRetrieveWindowContent=false`), não coleta nem envia dados, sem backup em nuvem.
- Vê apenas os apps com ícone (sem `QUERY_ALL_PACKAGES`).

## Publicar uma nova versão

```powershell
.\publicar-versao.ps1 -Versao 1.2.0 -Notas "O que mudou"
```

O script sobe o número da versão, compila o APK assinado, envia ao GitHub e cria a release.
Os aparelhos com o app instalado mostram a atualização em **Ajustes › Geral › Atualização de Software**.

> A chave de assinatura (`keystore.properties` e o arquivo `.jks`) fica fora do repositório.
> Guarde uma cópia: sem ela não é possível publicar atualizações que instalem por cima.
