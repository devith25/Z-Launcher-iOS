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

Baixe o APK mais recente em [Releases](../../releases/latest) e instale.
Depois, em **Ajustes › Z Launcher**, ative: Launcher Padrão, Acessibilidade, Acesso às Notificações e Modificar Ajustes do Sistema.

## Publicar uma nova versão

```powershell
.\publicar-versao.ps1 -Versao 1.2.0 -Notas "O que mudou"
```

O script sobe o número da versão, compila o APK assinado, envia ao GitHub e cria a release.
Os aparelhos com o app instalado mostram a atualização em **Ajustes › Geral › Atualização de Software**.

> A chave de assinatura (`keystore.properties` e o arquivo `.jks`) fica fora do repositório.
> Guarde uma cópia: sem ela não é possível publicar atualizações que instalem por cima.
