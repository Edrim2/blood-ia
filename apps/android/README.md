# blood-ia para Android (APK)

App leve (WebView) que abre a interface do blood-ia servida pelo próprio
servidor do projeto.

## Como funciona

O backend (`server/bleep`) serve o frontend compilado (`client/dist`) em
`http://HOST:PORTA/`. O APK só pede esse endereço e carrega tudo no WebView —
não há lógica duplicada no app.

## Requisitos no computador (servidor)

1. Gerar o frontend:

   ```bash
   npm install
   npm run build-web
   ```

2. Subir o servidor apontando para o `dist` e escutando em todas as
   interfaces (o padrão é `127.0.0.1`, que o celular não alcança):

   ```bash
   # dentro de server/ (crate bleep)
   cargo run --release -- \
     --host 0.0.0.0 --port 7878 \
     --frontend-dist /caminho/para/blood-ia/client/dist
   ```

   Depois abra `http://IP-DO-COMPUTADOR:7878` no navegador do celular antes
   de configurar o APK — se o navegador abrir a interface, o APK também vai.

## Gerar o APK

```bash
bash apps/android/build.sh
```

O APK sai em `apps/android/build/blood-ia.apk` (com cópia em
`blood-ia.apk` na raiz do repositório). Assinado com uma chave própria em
`build/blood-ia.keystore`, gerada automaticamente na primeira vez.

O script não usa Gradle: aapt2 → javac → d8 → zipalign → apksigner, com as
ferramentas do Android SDK (`ANDROID_HOME`, padrão `/opt/android-sdk`).

## No celular

1. Instale o APK (permita "fontes desconhecidas").
2. Digite o endereço do servidor (ex.: `192.168.0.10:7878`).
3. Use o botão ⚙ no topo para trocar o servidor ou recarregar.

Como o servidor costuma ser HTTP local, o app libera tráfego em texto claro
(`usesCleartextTraffic`). Links de fora abrem no navegador padrão; o botão
voltar do Android navega no histórico do WebView.
