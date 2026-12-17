# Jibwing — 혼자 촬영하는 크리에이터를 위한 AI 카메라맨

**나만의 촬영 크루. 혼자 촬영할 때도.**

[English](README.md) · [Español](README.es.md) · [日本語](README.ja.md) · **한국어** · [Deutsch](README.de.md)

[![옥상에서 혼자 촬영하는 Claudia: AI가 빛 쪽으로 반걸음 옮기라고 제안하고, 2배로 줌한 뒤 녹화를 시작해요](docs/images/jibwing-rooftop.webp)](https://youtu.be/0fi3qzldwiQ)

자기 자신을 찍을 때는 하필 화면을 판단할 수 없는 유일한 자리에 서 있게 돼요. Jibwing은 카메라 뒤에 AI를 둬요. AI는 DJI Osmo Pocket 3로 화면을 보고, 나는 이어폰으로 AI에게 말해요. 자리를 잡으러 가는 동안에도 대화는 이어져요. 얼굴에 빛이 어떻게 드는지 묻고, 1분 뒤에는 카메라를 살짝 위로 올려서 녹화를 시작해 달라고 할 수 있어요.

AI는 Claude, Gemini, GPT, Grok 중에서 직접 고르는 최첨단 모델이에요. 촬영 크루에게 말하듯 촬영 이야기든 다른 이야기든 편하게 말하면 되고, 외울 명령어는 없어요.

Jibwing은 Android 앱과 직접 운영하는 작은 서버로 이루어져 있어요. MIT 라이선스의 무료 오픈 소스이고, 본인의 AI 계정을 사용하기 때문에 쓴 만큼 제공업체에 직접 비용을 내요.

## 실제 영상

| <a href="https://youtu.be/0fi3qzldwiQ"><img src="docs/images/ad-rooftop.jpg" width="230" alt="One-woman crew: 옥상에서 혼자 촬영하는 Claudia"></a> | <a href="https://youtu.be/0EyBk-kMTGQ"><img src="docs/images/ad-scout.jpg" width="230" alt="Where should I film? 공원에서 AI와 촬영 장소를 찾는 Claudia"></a> | <a href="https://youtube.com/shorts/C7TV2X1HXIY"><img src="docs/images/ad-whisper.jpg" height="129" alt="Shhh... 도서관에서 AI에게 속삭이는 Claudia"></a> |
| --- | --- | --- |
| **옥상에서** (0:29). Mochi가 빛 쪽으로 반걸음 옮기라고 제안해요. Claudia가 2배 줌과 녹화를 부탁하자, Mochi가 테이크가 저장됐다고 확인해 줘요. | **조용한 장소 찾기** (0:54). 역광인 벤치, 시끄러운 분수, 좀 더 조용한 계단을 차례로 시도해요. Claudia를 따라가기 전에 Mochi가 손가락 네 개를 들어 달라고 해요. | **도서관에서 속삭이기** (0:15). 방 건너편에서 Claudia가 이어폰에 대고 "Mochi… closer"라고 속삭여요. 화면이 가까워지고, 대답은 Claudia에게만 들려요. |

Mochi는 이 영상 속 어시스턴트의 이름이에요. 내 어시스턴트에는 원하는 이름을 붙이고 그 이름으로 부르면 돼요.

### Are We Rolling?

<a href="https://youtu.be/SBn1annhzdc"><img src="docs/images/are-we-rolling.jpg" width="720" alt="Are We Rolling? Claudia의 뮤직비디오"></a>

Claudia는 이 촬영으로 노래까지 한 곡 만들었어요. [**Are We Rolling?**](https://youtu.be/SBn1annhzdc) (2:54)은 Claudia의 풀 뮤직비디오로, 해 질 녘 옥상, 서울의 골목, 밤의 도쿄 뒷골목, 공원과 도서관에서 혼자 촬영했어요. 비둘기도 놓치지 마세요.

## 할 수 있는 일

Jibwing은 모델을 카메라, 마이크, 휴대폰과 연결해요. 생각은 모델이 직접 하기 때문에 대본을 함께 검토하고, 장면을 따져 보고, 촬영과 전혀 상관없는 질문에 답하거나 웹에서 찾아볼 수도 있어요. 행동이 필요할 때는 Jibwing의 도구를 써요. 새로 화면을 보고, 영상이나 소리를 측정하고, Pocket을 움직이고, 녹화를 시작한 뒤, 결과를 다시 확인하고 나서야 잘됐다고 말해요.

### 진짜 대화

이름을 부르고, 말하는 도중에 끼어들고, 사람과 이야기하듯 이어서 물어보세요. 인트로 이야기를 10분 동안 하다가 모드를 바꾸지 않고 "좋아, 조금만 더 가까이, 그리고 녹화"라고 말할 수 있어요. 촬영 장소에 대한 메모를 기억해 달라고 하면 다음에도 기억해요. 앱도 잘 알아요. 무엇을 할 수 있는지, 어떤 설정이 어디 있는지 물으면 Jibwing 자체 가이드를 바탕으로 내 언어로 답해요.

### 화면을 측정해요

"얼굴에 빛이 어떻게 들어?" Pocket에서 새 프레임을 받아 측정해요. RGB와 휘도 히스토그램, 이미지에서 섀도와 하이라이트가 차지하는 비율, 3x3 격자별 밝기, 엣지 디테일까지요. 얼굴과 배경을 비교해 역광 자리가 왜 안 되는지 설명하고, 어디에 서면 좋을지 제안할 수 있어요.

### 장소의 소리를 들어요

"여기 시끄러워?" 주변 소리를 30초, 소음이 들쭉날쭉하면 60초 동안 녹음하고, 원하면 목소리 샘플도 녹음해요. 레벨, 피크, 주파수 대역을 알려 주고, 어떤 마이크로 측정했는지도 말해 줘요. 분석은 내 서버에서 이뤄져요. 분수와 계단을 숫자로 비교한 다음 고르세요.

### Pocket 3를 조작해요

팬, 틸트, 줌, 정지. Wi-Fi로 연결하면 Pocket 자체의 microSD 카드 녹화를 시작하고 멈추며, 정말 녹화 중인지 확인하고, 나중에 테이크가 저장됐는지도 확인해요. Pocket이 녹화하는 동안 어시스턴트는 한발 물러나 내 내레이션이 대화에 섞이지 않게 하고, 잠깐 멈춰 이름을 불렀을 때만 다시 응답해요. 노출이나 화이트 밸런스 같은 설정을 읽고 바꾼 뒤, 다시 읽어서 변경을 확인해요. 구도를 더 좋게 할 수 있으면 직접 카메라를 움직이거나 나에게 움직여 달라고 해요. Pocket은 회전, 틸트, 줌은 되지만 삼각대는 옮길 수 없다는 걸 알고 있으니까요. Pocket을 USB 웹캠으로 연결하면 미리 보기, 팬, 틸트, 수동 프레이밍을 쓸 수 있어요.

### 부탁한 사람을 따라가요

ActiveTrack을 켜기 전에 손가락을 무작위로 몇 개 들어 달라고 해서 누구를 따라갈지 확인해요. 얼굴 기준 정보는 그 세션 동안만 보관하고, Pocket이 추적을 시작하면 새 프레임을 확인해요. 추적 박스 안에 얼굴이 하나뿐이고 그게 맞는 사람인지를요. 이 확인에 실패하면 추적을 멈춰요. "다시 따라와"라고 하면 다시 따라가요. 물체를 추적할 때는("저 빨간 풍선 계속 따라가 줘") 새 화면에서 물체를 찾은 뒤, 두 자리 코드를 말해서 확인해 달라고 해요.

### 장면을 둘러보고 원하는 화면으로 돌아가요

삼각대를 고정한 채로 Pocket은 약 240도를 여섯 화면으로 훑고, 처음 위치로 돌아와 세션 동안 장면 지도를 기억할 수 있어요. 나중에 "계단 쪽으로 다시 돌아가"라고 하면 그쪽으로 돌아서 새로 화면을 보고 구도를 확인해요. 서버에서 제안 이미지를 켜면, 현재 화면을 바탕으로 제안하는 포즈나 구도 이미지를 만들어 휴대폰에 보여 줄 수도 있어요. 탭하면 이미지가 구석으로 작아져서 실시간 화면과 비교할 수 있어요.

### 듣고, 말하고, 보는 방법은 직접 골라요

마이크와 AI 음성 출력은 따로 고를 수 있어요. 둘 다 이어폰으로 하면 다른 사람에게는 들리지 않아요. 모임에서 친구들을 연출하고 있나요? AI 목소리를 휴대폰 스피커로 내보내면 모두에게 어디에 서야 할지 알려 줘요. 그동안 나는 이어폰으로 계속 AI와 이야기하면 돼요. 대화 중에 바꿔 달라고 해도 돼요.

Pocket 말고도, 허락하면 휴대폰의 전면 또는 후면 카메라로 볼 수 있어요. Pocket이 화면을 유지하는 동안 휴대폰으로 주변을 보여 주세요. Gemini Live에서는 빠른 턴, 선택형 추론을 지원하는 70개 이상 언어, 연속 듀플렉스 대화 중에서 고를 수 있고 촬영 코칭도 켤 수 있어요. AI가 Pocket 프레임을 초당 최대 1장씩 받아서(듀플렉스에서는 말하는 중에도 계속 살필 수 있어요) 고칠 만한 점이 보이면 먼저 말을 걸어요.

## 작동 방식

```mermaid
flowchart LR
    pocket["DJI Osmo Pocket 3"] <-->|"Wi-Fi + Bluetooth 또는 USB"| phone["Android 휴대폰<br/>Jibwing 앱"]
    earbuds["내 이어폰"] <-->|"음성"| phone
    phone <-->|"보안 WebSocket"| server["내 서버<br/>Jibwing + Opticnerve"]
    server <-->|"내 API 키"| ai["직접 고른 AI 제공업체<br/>Claude, Gemini, GPT, Grok"]
```

앱은 Pocket을 조작하고 대화 음성을 전달해요. 서버는 API 키를 보관하고, 대화를 시작하기 전에 어시스턴트의 이름을 인식하고, 영상과 소리를 측정하고, AI 제공업체와 통신해요. 휴대폰은 페어링 토큰만 받아요. Pocket은 영상을 자체 microSD 카드에 녹화해요.

## 내 데이터

Jibwing에는 자체 계정도 클라우드 서비스도 없어요. 내 휴대폰과 내 서버에서 돌아가요. 대화하고 화면을 보기 위해 필요한 음성, 프레임, 프롬프트를 내가 고른 AI 제공업체로, 내 계정을 통해 보내요. 이름 인식과 추적을 위한 얼굴 대조는 내 서버에서 이뤄지고, 얼굴 기준 정보는 그 세션 동안만 메모리에 보관돼요.

## 시작하기

**필요한 것**

- Android 13 이상 휴대폰. iOS 앱은 없어요.
- DJI Osmo Pocket 3.
- 직접 운영하는 컴퓨터나 서버(Python 3.11 이상, [uv](https://docs.astral.sh/uv/), ffmpeg). 휴대폰은 신뢰할 수 있는 HTTPS/WSS 주소로 접속해요. 자체 인증서, 리버스 프록시, 터널 중 하나를 쓰면 돼요.
- AI 제공업체 계정. 가이드에서는 ElevenLabs Agents를 써요. 키 하나로 음성 인식, 모델(기본값은 Claude), 목소리를 모두 해결해요. Gemini Live와 OpenAI Realtime도 쓸 수 있고 xAI도 되지만, Grok은 이미지를 볼 수 없어요. Gemini와 Grok은 스스로 웹을 검색하고, Claude와 GPT는 `jibwing chatgpt login`으로 서버에 로그인한 ChatGPT 플랜을 통해 검색해요.

Jibwing 자체는 무료예요. AI 제공업체가 사용한 만큼 요금을 청구해요. 지금은 서버를 준비하는 데 약간의 수고가 들고, 그 과정을 건너뛰고 싶은 분들을 위해 나중에 플러그 앤드 플레이 호스팅 옵션이 생길 수도 있어요. 직접 호스팅해도 Jibwing의 모든 기능을 쓸 수 있어요.

테스트 환경: Galaxy S25 Ultra와 Galaxy S22 Ultra, DJI Osmo Pocket 3, Galaxy Buds3 Pro.

**설치**

릴리스에서 서버와 엔진을 설치해요.

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
```

그다음 같은 [GitHub 릴리스](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/releases)의 APK를 휴대폰에 설치해요. HTTPS/WSS 경로를 준비했다면 서버를 설정하고 시작해요(주소와 파일 경로는 바꿔 주세요).

```sh
jibwing setup --hearing                 # local recognition of the assistant's name
jibwing secrets set ELEVENLABS_API_KEY  # asks for the key with hidden input
jibwing models fetch                    # face models, only needed for person following
jibwing start --gateway --provider elevenlabs --public-url wss://YOUR_SERVER/session --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

앱에서 페어링 파일을 가져오고, Pocket을 연결하고, 대화를 시작한 다음 어시스턴트의 이름을 부르세요. [시작 가이드](docs/getting-started.md)에서 보안 경로와 다른 제공업체를 포함해 각 단계를 설명해요.

## 문서

- [시작 가이드](docs/getting-started.md): 서버, 보안 게이트웨이, ElevenLabs 에이전트, Android 빌드.
- [Android 앱](docs/app.md): 화면, 설정, 오디오 라우팅.
- [컴패니언 레퍼런스](docs/companion.md): 대화, 제공업체, AI의 도구.

이 가이드는 영어로 되어 있어요.

Jibwing은 Opticnerve v0.3.0에 고정된 작은 Python 패키지와 Android 앱으로 이루어져 있어요. [Opticnerve](https://github.com/jordicor/opticnerve)는 카메라의 눈과 AI의 두뇌를 연결하는 오픈 엔진이고, [MyCamIsAlive](https://github.com/jordicor/mycamisalive)는 이 엔진을 가정용 카메라에 써요. 엔진에 비공개로 막아 둔 부분은 없어요.

## 라이선스와 기여

MIT. 모델과 서드파티 의존성은 각자의 라이선스를 따라요. 사람 추적에 쓰는 ArcFace 얼굴 모델은 비상업적 용도로만 쓸 수 있어요. Jibwing은 독립 프로젝트로, DJI와 제휴하거나 DJI의 보증을 받지 않았어요. DJI, Osmo, ActiveTrack은 SZ DJI Technology Co., Ltd.의 상표이며, 그 밖의 제품명에 대한 권리는 각 소유자에게 있어요.

버그, 아이디어, 실제 촬영 후기는 [issues](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/issues)에 남겨 주세요. 풀 리퀘스트도 환영해요.

## 만든 사람

**OjoCentauri 랩.** OjoCentauri는 플로리다에 있는 Acerting Art Inc.의 AI 부문이에요. Jibwing은 [Jordi Cor](https://jordicor.com)가 만들어요.

Jordi는 Neumann KU100 바이노럴 헤드와 시네마 카메라로, 주로 혼자서 야외 소리를 녹음해요. 그게 YouTube 채널 Acerting Art(구독자 43.3만 명, 조회수 3억 1,800만 회 이상)의 바탕이 된 작업이에요. 전 YouTube Certified 컨설턴트로, FC 바르셀로나를 포함해 30개가 넘는 채널과 일했어요. Jibwing은 그가 한 번도 가져 보지 못한 촬영 크루예요.

개발 과정 팔로우: [YouTube](https://youtube.com/@JordiCor) · [LinkedIn](https://www.linkedin.com/in/jordicor/) · [X](https://x.com/jordicor)

랩의 다른 프로젝트: [GranSabio](https://gransabio.jordicor.com), 그리고 [jordicor.com](https://jordicor.com)의 Aurvek, Axiotheon, KatariShoji, Atagia.
