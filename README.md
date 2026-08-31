# Jebi Glasses

카메라에 등록된 구성원이 잡히면 실시간으로 그 사람 정보를 얼굴 옆에 표시해주는 Android MVP입니다.
스마트 글라스로 이식하기 전, 동일한 인식 로직을 스마트폰에서 먼저 검증하기 위해 만들었습니다.

## 뭘 하는 앱인가

1. **구성원 등록** — 사진을 고르고 이름/메모를 입력하면, 앱이 온디바이스로 얼굴 임베딩을 추출해 Firebase에 동기화합니다.
2. **후면 카메라를 사람에게 비추기만 하면 됨** — 셔터도, "촬영하기" 버튼도 없습니다. 카메라 스트림을 계속 분석합니다.
3. **등록된 구성원이면 얼굴 옆에 정보 오버레이**가 뜨고, 움직여도 따라갑니다. 등록 안 된 사람이면 **아무 반응도 없습니다.**

## 왜 이렇게 만들었나

여기서 내린 설계 결정 대부분은 하나의 제약에서 나왔습니다 — **결국 스마트 글라스로 이식해야 한다**는 것. 스마트 글라스는 보통 스마트폰보다 저사양이고, Play 서비스가 온전히 없는 AOSP 기반 Android를 쓰는 경우가 많고, 항상 네트워크가 연결돼 있지도 않습니다.

- **인식은 서버 왕복이 아니라 온디바이스로** — 오프라인에서도 동작하고, 실시간 오버레이가 가능할 만큼 지연이 짧고, "이 사람 누구지"를 확인하려고 얼굴 사진을 어디로 전송할 필요가 없습니다.
- **ML Kit도 Play-Services-unbundled가 아닌 bundled 버전 사용** — Play 서비스가 온전히 설치 안 된 기기에서도 인식이 계속 동작합니다.
- **인식 코어는 CameraX의 `ImageProxy`가 아니라 순수 `Bitmap`을 입력으로 받음** — 나중에 글라스 벤더의 카메라 SDK로 옮길 때 어댑터만 새로 짜면 되고, 인식 파이프라인 자체는 다시 안 짜도 됩니다.
- **오버레이는 철저히 데이터 기반**(좌표+텍스트 입력, 그리기만 출력) — 글라스 디스플레이는 자기만의 렌더러를 붙이면 되고 인식 로직은 안 건드려도 됩니다.
- **얼굴 임베딩 모델은 파일 하나만 바꾸면 교체 가능** — 아래 [얼굴 임베딩 모델](#얼굴-임베딩-모델) 참고.

## 아키텍처

```mermaid
flowchart LR
    Cam[후면 카메라<br/>CameraX 프리뷰] --> Det[ML Kit<br/>얼굴 검출<br/>매 프레임]
    Det --> Track{신규 얼굴이거나<br/>매칭이 오래됐나?}
    Track -- yes --> Embed[크롭 + 정렬<br/>→ TFLite 임베딩]
    Embed --> Match[캐시된 구성원 임베딩과<br/>코사인 유사도 비교]
    Match --> Cache[(얼굴별<br/>매칭 캐시)]
    Track -- no --> Cache
    Cache --> Overlay[오버레이: 매칭된 얼굴 옆에만<br/>이름 + 정보 표시]

    Reg[등록 화면] --> Embed2[크롭 + 정렬<br/>→ TFLite 임베딩] --> FS[(Firestore + Storage)]
    FS -- 실시간 리스너 --> Room[(Room 캐시,<br/>메모리 스냅샷)]
    Room --> Match
```

얼굴 검출은 매 프레임 돌려서 박스가 부드럽게 움직이도록 하고, 비용이 큰 임베딩 계산은 추적 중인 얼굴이 새로 나타났거나 마지막 매칭이 약 1.5초 이상 지났을 때만 실행합니다. Firestore가 구성원 데이터의 원본이고, 앱은 이를 로컬 Room 캐시로 미러링해서 프레임마다 매칭할 때 디스크나 네트워크를 전혀 건드리지 않습니다.

## 기술 스택

| 영역 | 선택 |
|---|---|
| 언어 / UI | Kotlin, Jetpack Compose |
| 카메라 | CameraX (후면 프리뷰 + `ImageAnalysis`) |
| 얼굴 검출 | ML Kit Face Detection (bundled) |
| 얼굴 임베딩 | TFLite, 온디바이스 — 아래 참고 |
| 백엔드 | Firebase Firestore + Storage, 로컬 Room 캐시로 동기화 |
| 배포 | Firebase App Distribution |

### 얼굴 임베딩 모델

[`app/src/main/assets/mobilefacenet.tflite`](app/src/main/assets/mobilefacenet.tflite)는
[sirius-ai/MobileFaceNet_TF](https://github.com/sirius-ai/MobileFaceNet_TF)의 사전학습
체크포인트를 변환한 것입니다 (**Apache-2.0** — 이 저장소를 모델 가중치까지 포함해서 공개(Public)로
둘 수 있도록 일부러 이 라이선스를 골랐습니다. 더 잘 알려진 InsightFace의 "buffalo" 계열 모델도
먼저 검토했지만, 가중치가 비상업 연구용으로만 제한돼 있어 제외했습니다). 입력 112×112, 출력
128차원, LFW 벤치마크 기준 약 99.4%. 원본 TensorFlow frozen graph를 TFLite로 변환한 뒤 원본
그래프 출력과 수치적으로 일치하는지(코사인 유사도 ~1.0) 검증했습니다 — 전체 출처 표기는
[`NOTICE.md`](NOTICE.md) 참고. 다른 모델로 바꾸고 싶으면
[`FaceEmbeddingModel.kt`](app/src/main/java/com/jebi/glasses/recognition/FaceEmbeddingModel.kt)
파일 하나만 고치면 됩니다.

## 프로젝트 구조

```
app/src/main/java/com/jebi/glasses/
  camera/            CameraX 파이프라인 → 순수 Bitmap 프레임으로 변환
  recognition/        검출 → 정렬 → 임베딩 → 매칭, CameraX에 의존하지 않음
  data/                Member 모델, Firestore 소스, Room 캐시, Repository
  ui/
    recognition/       실시간 카메라 화면 + 오버레이
    registration/       구성원 추가/수정
    management/         구성원 목록
```

## 시작하기

빌드·실행 전에 본인 계정/데이터로 채워야 하는 것이 3가지 있습니다 — 전체 과정은
**[SETUP.md](SETUP.md)** 참고:

1. Android Studio로 열기 (Gradle wrapper jar / SDK 컴포넌트 자동 생성)
2. 본인 Firebase 프로젝트 연결 (`google-services.json`)
3. (얼굴 임베딩 모델은 이미 포함되어 있어 별도로 받을 필요 없음)

## 현재 MVP 범위

구성원 등록(생성/조회/수정/삭제), 실시간 오버레이가 있는 인식, 전/후면 카메라 전환, Firebase
기반 동기화까지 구현되어 있습니다. 아직 없는 것: 라이브니스(스푸핑 방지), 로그인/인증, 관리자
웹 대시보드 — 각각 왜 뺐는지는 [SETUP.md](SETUP.md)에 정리해뒀습니다.

## 라이선스

앱 코드: 아직 별도 라이선스 파일 없음(기본값은 모든 권리 보유). 포함된 얼굴 임베딩 모델은
Apache-2.0이며, 출처 표기와 변경 사항은 [`NOTICE.md`](NOTICE.md)에서 확인할 수 있습니다.
