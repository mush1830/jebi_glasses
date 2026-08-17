# 실행 전 필수 설정

코드는 모두 작성되어 있지만, 아래 3가지는 본인 계정/데이터라서 직접 채워야 빌드·실행이 됩니다.

## 1. Android Studio로 열기

이 환경에는 Gradle/Android SDK가 없어 여기서 빌드 검증을 하지 못했습니다. Android Studio(Iguana 이상 권장)에서 `jebi_glasses` 폴더를 열면 Gradle Sync 과정에서 wrapper jar를 자동 생성하고 필요한 SDK 컴포넌트를 내려받습니다.

## 2. Firebase 프로젝트 연결 (google-services.json)

1. https://console.firebase.google.com 에서 새 프로젝트 생성
2. "Android 앱 추가" → 패키지 이름에 `com.jebi.glasses` 입력
3. 다운로드한 `google-services.json`을 `app/google-services.json` 위치에 저장 (이미 `.gitignore`에 등록되어 있음)
4. Firebase 콘솔에서 **Firestore Database**와 **Storage**를 각각 "테스트 모드"로 생성

MVP는 로그인 기능이 없으므로 보안 규칙이 느슨합니다. 사내 데모 용도로 아래 정도면 충분하고, 외부 배포 전에는 반드시 강화해야 합니다.

Firestore 규칙 (콘솔 > Firestore Database > 규칙):
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /members/{memberId} {
      allow read, write: if true;
    }
  }
}
```

Storage 규칙 (콘솔 > Storage > 규칙):
```
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /members/{memberId}/{fileName} {
      allow read, write: if true;
    }
  }
}
```

## 3. 얼굴 임베딩 모델 파일 (mobilefacenet.tflite)

`app/src/main/assets/mobilefacenet.tflite`에 모델이 이미 포함되어 있어 별도로 받으실 필요 없습니다.

- 현재 모델: **sirius-ai/MobileFaceNet_TF**의 사전학습 체크포인트(`MobileFaceNet_9925_9680.pb`, LFW 99.4%+) — 이 저장소는 **Apache-2.0 라이선스**를 저장소 전체(코드+`pretrained_model/` 포함)에 적용하고 있어, InsightFace buffalo 계열과 달리 모델 가중치 사용에 별도 제한이 없습니다. 원본 TensorFlow frozen graph를 TFLite(float16)로 직접 변환했고, 원본 그래프 출력과 코사인 유사도 ~1.0(float32)/~0.99997(float16)로 수치 검증까지 마쳤습니다
- 입력 112×112, 출력 **128차원** — 이전 모델(buffalo_sc, 512차원)과 임베딩 공간이 완전히 달라 호환되지 않으므로, **기존에 등록한 구성원은 모두 다시 등록해야 합니다**
- 유사도 임계값(`EmbeddingMatcher.DEFAULT_THRESHOLD`)을 모델 교체에 맞춰 0.5로 리셋했습니다 — 이전 모델에서 튜닝했던 값(0.35~0.45)은 임베딩 공간이 달라져서 더 이상 의미 없고, 처음부터 다시 실측 조정이 필요합니다
- 다른 모델로 바꾸고 싶으면 `FaceEmbeddingModel.kt`의 `INPUT_SIZE`/`EMBEDDING_SIZE`/`MODEL_FILE`/`MODEL_TAG` 상수만 바꾸면 됩니다

**라이선스**: Apache-2.0이라 상업적 이용에 제약이 없고, 저장소를 Public으로 공개해도 문제없습니다. 다만 이 모델 역시 (다른 대부분의 공개 얼굴인식 모델처럼) 대규모 공개 얼굴 데이터셋으로 학습되어 있어 — 실제 제품으로 출시하기 전에는 라이선스와 별개로 생체정보 처리에 대한 개인정보보호법(국내는 개인정보보호법상 생체인식정보는 민감정보로 별도 동의 필요) 검토는 항상 필요합니다.

## 4. Firebase App Distribution (팀원 테스트 배포)

`app/build.gradle.kts`에 플러그인은 이미 설정해뒀습니다. 아래는 한 번만 하면 되는 준비 작업입니다.

1. **Firebase 콘솔에서 테스터 그룹 생성**: 콘솔 > 왼쪽 메뉴 "릴리즈 및 모니터링" > App Distribution > "시작하기" > "테스터 및 그룹" 탭 > 그룹 이름 `testers`로 생성 → 팀원 이메일 추가 (구글 계정 이메일이면 앱 알림, 아니어도 이메일로 링크 받음)
2. **Firebase CLI 설치 및 로그인** (PC에 Node.js 필요):
   ```
   npm install -g firebase-tools
   firebase login
   ```
   `firebase login`은 브라우저가 열리고 본인 구글 계정으로 로그인하는 과정이라 직접 하셔야 합니다. 로그인 정보는 CLI가 기억해서 이후 명령어에 자동으로 쓰입니다.
3. **빌드 + 배포**: 프로젝트 루트에서
   ```
   ./gradlew assembleDebug appDistributionUploadDebug
   ```
   (Windows PowerShell이면 `./gradlew.bat ...`) 이 명령이 디버그 APK를 빌드해서 `testers` 그룹 전원에게 자동으로 배포 알림을 보냅니다.
4. 팀원은 초대 이메일의 링크를 열어 "Firebase App Tester" 앱(최초 1회 설치)을 통해 앱을 설치하면 됩니다. 이후 업데이트도 같은 방식으로 새 버전 알림이 옵니다.

앱 코드를 수정할 때마다 3번 명령어만 다시 실행하면 팀원들에게 새 빌드가 배포됩니다. `releaseNotes`는 `app/build.gradle.kts`의 `firebaseAppDistribution { }` 블록에서 매번 바꿔도 되고 지금처럼 고정 문구로 둬도 됩니다.

## 실행 후 확인할 것

1. 등록 화면에서 팀원 2~3명 사진+정보 등록 → Firebase 콘솔에서 Firestore 문서와 Storage 사진이 올라갔는지 확인
2. 인식 화면에서 후면 카메라로 등록된 사람을 비춰 이름/정보가 얼굴 옆에 뜨는지, 움직여도 따라오는지 확인
3. 등록 안 된 사람을 비췄을 때 아무것도 안 뜨는지 확인
4. `EmbeddingMatcher.DEFAULT_THRESHOLD`(현재 0.5, 어림값)가 오탐/미탐이 있으면 실측 데이터로 조정
5. (기존에 구버전 모델로 등록한 구성원이 있다면) 전부 삭제 후 재등록
