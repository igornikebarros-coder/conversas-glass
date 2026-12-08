# Conversas Glass

App Android que mostra suas conversas do **WhatsApp e de qualquer outro app de mensagens** em cartões **Liquid Glass**: nome da pessoa, a última mensagem e quantas mensagens estão pendentes.

![Prévia](docs/resumo.jpg)

## Recursos
- Lê as notificações de conversa (MessagingStyle) de qualquer app: WhatsApp, Telegram, Instagram, Messenger, SMS…
- Nome, última mensagem (com o remetente em grupos), foto, ícone do app e contador de pendentes.
- O contador zera quando você lê a conversa (a notificação some).
- Toque no cartão para abrir a conversa direto no app.
- 7 temas Liquid Glass: Vidro claro, Preto degradê, Grafite, Azul oceano, Aurora roxo e rosa, Esmeralda e Âmbar.
- Filtro de apps: escolha de quais apps mostrar.
- 3 widgets redimensionáveis, no tema escolhido:
  - **Contato** (2x2): foto, botões de ligar e mensagem, ícone do app, hora, "+N" pendentes e a última mensagem. Ao adicionar, escolha a conversa ou "Mais recente".
  - **Carrossel**: deslize entre as conversas recentes.
  - **Lista de conversas**.

## Instalação
1. Baixe o APK em [Releases](../../releases) e instale.
2. Abra o app e toque em **Permitir acesso** (acesso às notificações).
3. Se aparecer "Configuração restrita": Configurações › Apps › Conversas Glass › ⋮ › **Permitir configurações restritas**, e tente de novo.

## Limitações
- Só aparecem conversas que chegaram como notificação depois de liberar o acesso (o app não lê o histórico dos outros apps).
- Se você silenciar as notificações de um app/conversa, ela não aparece.
- Alguns apps não usam o formato de conversa (MessagingStyle); nesses o contador é estimado.
- O atalho que abre a conversa exata só funciona enquanto a notificação existir; depois, o app é aberto.
- O botão de ligar abre o discador só quando o app informa o número do contato; senão, abre a conversa.

## Compilar
`./build.sh` (JDK 17 + Android SDK 36). A assinatura vem de `signing.properties` (não versionado).
