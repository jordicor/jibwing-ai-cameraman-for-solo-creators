# Jibwing — ひとりで撮るクリエイターのための AI カメラマン

**あなたの撮影クルー。ひとりで撮るときも。**

[English](README.md) · [Español](README.es.md) · **日本語** · [한국어](README.ko.md) · [Deutsch](README.de.md)

[![屋上でひとり撮影する Claudia。AI が光のほうへ半歩寄るよう提案し、2倍にズームして録画を始める](docs/images/jibwing-rooftop.webp)](https://youtu.be/0fi3qzldwiQ)

自分を撮るとき、あなたが立っているのは、ショットを判断できない唯一の場所です。Jibwing は、あなたのためにカメラの後ろに AI を置きます。AI は DJI Osmo Pocket 3 を通して見て、あなたはイヤホン越しに話しかけます。立ち位置に移動するあいだも会話は続きます。顔にどう光が当たっているかを聞き、その1分後には少しだけカメラを上に向けて録画を始めてもらう。そんな使い方ができます。

AI は Claude、Gemini、GPT、Grok から選べる最先端のモデルです。撮影クルーの誰かに話すように、ショットのことでも、それ以外のことでも話しかけられます。覚えるコマンドはありません。

Jibwing は Android アプリと、自分で動かす小さなサーバーでできています。MIT ライセンスの無料オープンソースで、あなた自身の AI アカウントを使うので、使った分はプロバイダーに直接支払います。

## 実際の様子

| <a href="https://youtu.be/0fi3qzldwiQ"><img src="docs/images/ad-rooftop.jpg" width="230" alt="One-woman crew: 屋上でひとり撮影する Claudia"></a> | <a href="https://youtu.be/0EyBk-kMTGQ"><img src="docs/images/ad-scout.jpg" width="230" alt="Where should I film? 公園で AI と撮影場所を探す Claudia"></a> | <a href="https://youtube.com/shorts/C7TV2X1HXIY"><img src="docs/images/ad-whisper.jpg" height="129" alt="Shhh... 図書館で AI にささやく Claudia"></a> |
| --- | --- | --- |
| **屋上で**（0:29）。Mochi が光のほうへ半歩寄るよう提案します。Claudia が2倍ズームと録画を頼むと、Mochi はテイクが保存されたことを確認します。 | **静かな場所を探して**（0:54）。逆光のベンチ、うるさい噴水、もっと静かな階段を試します。Claudia を追いかける前に、Mochi は指を4本立てるよう頼みます。 | **図書館でささやく**（0:15）。部屋の反対側から、Claudia がイヤホンに「Mochi… closer」とささやきます。フレームが寄り、答えは彼女にだけ聞こえます。 |

Mochi はこの動画でのアシスタントの名前です。あなたのアシスタントには好きな名前を付けて、その名前で呼びかけます。

### Are We Rolling?

<a href="https://youtu.be/SBn1annhzdc"><img src="docs/images/are-we-rolling.jpg" width="720" alt="Are We Rolling? Claudia のミュージックビデオ"></a>

この撮影から、Claudia は1曲作ってしまいました。[**Are We Rolling?**](https://youtu.be/SBn1annhzdc)（2:54）は彼女のフルミュージックビデオで、夕暮れの屋上、ソウルの路地、夜の東京の裏通り、公園、図書館で、ひとりで撮影されました。ハトもお見逃しなく。

## できること

Jibwing はモデルをカメラ、マイク、スマートフォンにつなぎます。考えるのはモデル自身なので、台本について話し合ったり、シーンについて考えたり、撮影とまったく関係のない質問に答えたり、ウェブで調べたりできます。行動が必要なときは Jibwing のツールを使います。改めて映像を見て、映像や音を測り、Pocket を動かし、録画を始め、結果を確かめてから、うまくいったと伝えます。

### 本物の会話

名前で呼びかけ、話の途中で割り込み、人と話すように続けて質問できます。イントロについて10分話したあとで、モードを切り替えずに「よし、もう少し寄って、回して」と言えます。撮影場所についてのメモを覚えておくよう頼めば、次回もそのメモを覚えています。アプリのことも知っています。何ができるのか、ある設定がどこにあるのかを聞けば、Jibwing 自身のガイドをもとに、あなたの言語で答えます。

### ショットを測る

「顔の光、どう？」Pocket から新しいフレームを取得して測定します。RGB と輝度のヒストグラム、シャドウやハイライトに入っている割合、3x3 グリッドごとの明るさ、エッジのディテールです。顔と背景を比べて逆光の場所がなぜうまくいかないかを説明し、どこに立てばいいかを提案できます。

### 場所の音を聴く

「ここ、うるさい？」環境音を30秒、音が出たり止んだりするなら60秒録音し、必要ならあなたの声のサンプルも録ります。レベル、ピーク、周波数帯域を報告し、どのマイクで測ったかも伝えます。解析はあなたのサーバーで行われます。噴水と階段を数値で比べてから選べます。

### Pocket 3 を操作する

パン、ティルト、ズーム、停止。Wi-Fi 経由では、Pocket 本体の microSD カードへの録画を開始・停止し、本当に録画中かを確認し、あとでテイクが保存されたことを確かめます。録画中はアシスタントが身を引くため、あなたのナレーションが会話に混ざらず、一息おいて名前を呼んだときだけ再び応じます。露出やホワイトバランスなどの設定を読み取って変更し、もう一度読み取って変更を確認します。構図を良くできるときは、自分でカメラを動かすか、あなたに動いてもらうよう頼みます。Pocket は回転、ティルト、ズームはできても三脚は動かせない、とわかっているからです。Pocket を USB でウェブカメラとして接続した場合は、プレビュー、パン、ティルト、手動フレーミングが使えます。

### 頼んだ人を追いかける

ActiveTrack をオンにする前に、ランダムな本数の指を立てるよう頼み、誰を追えばいいかを確かめます。顔の参照データはそのセッションのあいだだけ保持し、Pocket が追尾を始めたら、新しいフレームで、追尾枠の中に顔がひとつだけあり、それが正しい人かどうかを確認します。この確認に失敗すると追尾を止めます。「もう一度ついてきて」と言えば、またあなたを追います。物を追う場合（「あの赤い風船を追い続けて」）は、新しい映像の中でそれを見つけ、口頭の2桁のコードで確認するよう求めます。

### シーンを下見して、ショットに戻る

三脚を動かさずに、Pocket は約240度を6つのビューで見渡し、元の位置に戻って、セッション中はシーンのマップを保持できます。あとで「階段のほうに戻って」と言えばそちらを向き、改めて映像を見て構図を確認します。サーバーで提案画像をオンにすると、今のビューから提案するポーズや構図の画像を作ってスマートフォンに表示することもできます。タップすると画像が隅に縮小され、ライブ映像と見比べられます。

### 聞き方、話し方、見え方を選べる

マイクと AI の音声出力は別々に選べます。両方ともイヤホンにすれば、ほかの人には聞こえません。友だちが集まった撮影で指示を出すなら、AI の声をスマートフォンのスピーカーから流して全員に立ち位置を伝えてもらい、あなたはイヤホンで AI と話し続けられます。会話中に切り替えを頼むこともできます。

Pocket のほかに、許可すればスマートフォンの前面カメラや背面カメラでも見られます。Pocket がショットを保ったまま、スマートフォンで周囲を見せられます。Gemini Live では高速なターン制、任意推論つきの 70 以上の言語、連続デュプレックス会話から選べ、構図アドバイスもオンにできます。AI は Pocket のフレームを最大で毎秒1枚受け取り（デュプレックスでは話しているあいだも観察できます）、直したほうがいい点に気づくと自分から話しかけます。

## 仕組み

```mermaid
flowchart LR
    pocket["DJI Osmo Pocket 3"] <-->|"Wi-Fi + Bluetooth、または USB"| phone["Android スマートフォン<br/>Jibwing アプリ"]
    earbuds["あなたのイヤホン"] <-->|"音声"| phone
    phone <-->|"安全な WebSocket"| server["あなたのサーバー<br/>Jibwing + Opticnerve"]
    server <-->|"あなたの API キー"| ai["選んだ AI プロバイダー<br/>Claude、Gemini、GPT、Grok"]
```

アプリは Pocket を操作し、会話の音声を中継します。サーバーは API キーを保管し、会話を始める前にアシスタントの名前を認識し、映像と音の測定を行い、AI プロバイダーとやり取りします。スマートフォンが受け取るのはペアリングトークンだけです。Pocket は動画を自分の microSD カードに記録します。

## あなたのデータ

Jibwing には独自のアカウントもクラウドサービスもなく、あなたのスマートフォンとサーバーで動きます。あなたと話し、ショットを見るために、必要な音声、フレーム、プロンプトを、あなたが選んだ AI プロバイダーへ、あなたのアカウントで送ります。名前の認識と、追尾のための顔の照合はあなたのサーバーで行われ、顔の参照データはそのセッションのあいだだけメモリに保持されます。

## はじめに

**必要なもの**

- Android 13 以降のスマートフォン。iOS アプリはありません。
- DJI Osmo Pocket 3。
- 自分で動かすコンピューターまたはサーバー（Python 3.11 以降、[uv](https://docs.astral.sh/uv/)、ffmpeg）。スマートフォンからは信頼できる HTTPS/WSS アドレスでつなぎます。自前の証明書、リバースプロキシ、トンネルのいずれかを使います。
- AI プロバイダーのアカウント。ガイドでは ElevenLabs Agents を使い、1つのキーで聞き取り、モデル（標準は Claude）、音声をまかなえます。Gemini Live と OpenAI Realtime も使え、xAI も使えますが、Grok は画像を見られません。Gemini と Grok は自分でウェブ検索します。Claude と GPT は、`jibwing chatgpt login` でサーバーにサインインした ChatGPT プランを通じて検索します。

Jibwing 自体は無料です。AI プロバイダーからは使った分が請求されます。今のところサーバーの準備には少し手間がかかります。その手間を省きたい人向けに、プラグアンドプレイのホスト型オプションが将来登場するかもしれません。セルフホストでも Jibwing のすべての機能が使えます。

動作確認済み: Galaxy S25 Ultra と Galaxy S22 Ultra、DJI Osmo Pocket 3、Galaxy Buds3 Pro。

**インストール**

リリースからサーバーとエンジンをインストールします。

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
```

続いて、同じ [GitHub リリース](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/releases)の APK をスマートフォンにインストールします。HTTPS/WSS の経路を用意したら、サーバーを設定して起動します（アドレスとファイルパスは置き換えてください）。

```sh
jibwing setup --hearing                 # local recognition of the assistant's name
jibwing secrets set ELEVENLABS_API_KEY  # asks for the key with hidden input
jibwing models fetch                    # face models, only needed for person following
jibwing start --gateway --provider elevenlabs --public-url wss://YOUR_SERVER/session --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

アプリでペアリングファイルを読み込み、Pocket を接続し、会話を始めてアシスタントの名前を呼びます。[スタートガイド](docs/getting-started.md)では、安全な経路やほかのプロバイダーも含めて、各手順を説明しています。

## ドキュメント

- [スタートガイド](docs/getting-started.md): サーバー、安全なゲートウェイ、ElevenLabs エージェント、Android のビルド。
- [Android アプリ](docs/app.md): 画面、設定、音声のルーティング。
- [コンパニオンリファレンス](docs/companion.md): 会話、プロバイダー、AI のツール。

これらのガイドは英語です。

Jibwing は、Opticnerve v0.3.0 に固定された小さな Python パッケージと Android アプリでできています。[Opticnerve](https://github.com/jordicor/opticnerve) はカメラの目と AI の頭脳をつなぐオープンなエンジンで、[MyCamIsAlive](https://github.com/jordicor/mycamisalive) はこれを家庭用カメラに使っています。エンジンに非公開の部分はありません。

## ライセンスと貢献

MIT。モデルやサードパーティの依存関係は、それぞれのライセンスに従います。人物の追尾に使う ArcFace の顔モデルは非商用利用に限られます。Jibwing は独立したプロジェクトで、DJI とは提携しておらず、DJI の承認も受けていません。DJI、Osmo、ActiveTrack は SZ DJI Technology Co., Ltd. の商標で、その他の製品名はそれぞれの所有者に帰属します。

バグ、アイデア、実際の撮影でのレポートは [issues](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/issues) へどうぞ。プルリクエストも歓迎します。

## 作っている人

**OjoCentauri のラボ。** OjoCentauri はフロリダに拠点を置く Acerting Art Inc. の AI 部門です。Jibwing は [Jordi Cor](https://jordicor.com) が開発しています。

Jordi は Neumann KU100 バイノーラルヘッドとシネマカメラを使い、たいていひとりで屋外の音を録っています。それが YouTube の Acerting Art（登録者43.3万人、再生回数3億1,800万回以上）を支える仕事です。元 YouTube Certified コンサルタントでもあり、FC バルセロナを含む30以上のチャンネルと仕事をしてきました。Jibwing は、彼が持てなかった撮影クルーです。

開発をフォロー: [YouTube](https://youtube.com/@JordiCor) · [LinkedIn](https://www.linkedin.com/in/jordicor/) · [X](https://x.com/jordicor)

ラボのほかのプロジェクト: [GranSabio](https://gransabio.jordicor.com)、そして [jordicor.com](https://jordicor.com) の Aurvek、Axiotheon、KatariShoji、Atagia。
