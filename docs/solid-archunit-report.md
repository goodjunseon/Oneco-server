# Oneco SOLID 리팩토링 결과

`refactor/1`에서 이슈 #1의 범위를 구현했다. 비교 기준은 이슈를 작성할 때 검토한 `dev`의 `1768761`이다. [GitHub 이슈 #1](https://github.com/goodjunseon/Oneco-server/issues/1) [기준 커밋](https://github.com/goodjunseon/Oneco-server/commit/176876196c06582492c92d225ac484bc5436f0e9)

리팩토링에 앞서 테스트의 Claims 생성 코드를 JJWT 0.13 빌더에 맞췄다. 회원 역할, 주입하는 모의 저장소, 기대하는 예외 코드도 실제 계약에 맞게 수정했다. 카카오 오류 DTO는 `error_description`을 읽도록 고쳤다. 기존 단위 테스트 27개가 통과한 뒤 구조를 변경했다. [초기 설계안](solid-archunit-plan.md)

## P1 애플리케이션의 직접 의존 제거

의존 역전(DIP)은 서비스가 사용할 계약을 포트에 두고 저장소나 외부 API 어댑터가 그 계약을 구현한다는 뜻이다. 인터페이스 분리(ISP)는 각 호출자가 필요한 조회와 저장 메서드만 알게 한다. 단일 책임(SRP)은 같은 이유로 바뀌는 규칙과 코드를 한곳에 모은다.

| 항목 | 변경 전후 | 확인한 동작 |
| --- | --- | --- |
| 퀴즈 시작 (DIP) | `StartQuizAttemptService`의 어댑터 직접 호출을 기존 `StudyRecordPersistencePort.findByIdWithAttempts()`로 교체했다. 조회와 저장에 같은 포트를 쓴다. | 첫 출제 순서, 저장 후 생성된 시도 ID, 기록 없음과 권한 오류를 확인했다. [시작 테스트][quiz-start] |
| 홈 대시보드 (DIP, ISP) | `GetHomeDashboardService`의 `StudyRecordJpaRepository` 호출을 조회 전용 `HomeDashboardStudyRecordReadPort`로 옮겼다. 기존 어댑터가 쿼리를 실행한다. | 부모가 요청해도 자녀 기록으로 조회하고 같은 진행률과 공개 일차를 반환한다. [조회 동작 테스트][study-read] |
| 미션 조회 (SRP, DIP) | `MissionReadService`는 회원 저장소와 HTTP 응답 DTO를 직접 참조했다. 닉네임은 `MemberNicknamePort`로 조회한다. `MissionController`는 `MissionReadUseCase`의 결과를 `CursorResponse` 등 HTTP 응답으로 변환한다. | 기본 페이지 크기, 커서, 빈 목록, 가족 접근 권한, 회원 없음과 닉네임 없음의 차이, 기존 응답 JSON 필드를 확인했다. [미션 조회 테스트][mission-read] [응답 테스트][mission-response] |
| 카카오 로그인 (DIP, OCP) | `AuthService`와 `KakaoOidcService`가 나눠 갖던 토큰 교환과 OIDC 검증을 `KakaoLoginAdapter`로 옮겼다. 로그인 서비스는 `SocialLoginPort`에서 검증된 사용자 정보를 받는다. 카카오 응답 형식이 바뀌어도 회원 처리 코드는 그대로 쓸 수 있다. | 누락된 ID 토큰, 디코더 검증 실패, aud 검증과 로그인 세 분기를 확인했다. [카카오 어댑터 테스트][kakao-test] [로그인 테스트][auth-test] |
| 회원 조회와 저장 (DIP, ISP) | `AuthService`의 저장은 `MemberSavePort`, `TokenReissueService`의 조회는 기존 `MemberPersistencePort`로 옮겼다. 도메인의 Spring Data `SocialAccountRepository`는 조회 포트와 저장 포트로 나누고 JPA 구현을 인프라에 뒀다. | 신규 회원과 소셜 계정 저장, 기존 역할로 재발급, 저장한 소셜 계정의 회원 재조회를 확인했다. [재발급 테스트][refresh-test] [영속성 테스트][social-jpa] |

## P2 도메인 규칙과 패키지 순환

상태를 바꾸는 객체가 변경 조건도 확인한다. 개방-폐쇄 원칙(OCP)은 상태 분류나 판정 기준을 고칠 때 같은 기준을 쓰는 조회와 저장 코드를 함께 수정하는 일을 줄인다.

| 항목 | 변경 전후 | 확인한 동작 |
| --- | --- | --- |
| 퀴즈 채점과 재시도 (SRP) | 출제 ID 검증은 `QuizAttempt`, 재시도 문제 선택은 `StudyRecord`, 잔여 횟수 계산은 `AttemptNo`가 맡는다. 시작과 제출 서비스의 중복 계산을 걷었다. | 재시도 문제 순서, 출제 ID 불일치, 제출일과 뉴스 공개 시점, 중복 시작의 `STUDY_409_1`을 확인했다. [시작 테스트][quiz-start] [제출 테스트][quiz-submit] |
| 학습 열람, 이력, 북마크 (SRP, DIP) | `StartStudyService`에서 미션과 공개 일차 검증을 모았다. `HistoryService`는 조회 대상 결정과 결과 조립을 분리하고 컨트롤러는 이력 입력 포트를 호출한다. 북마크 호출에는 컨트롤러에서 뽑은 회원 ID와 역할을 넘긴다. | 부모 열람 시 기록 미생성, 자녀 선택과 북마크 필터, 이력 커서 오류, 북마크 소유권을 확인했다. [조회 동작 테스트][study-read] |
| 미션 승인과 상태 변경 (SRP) | `MissionApprovalService`가 검사하던 승인 조건은 상태를 바꾸는 `Mission`으로 옮겼다. `MissionBatchService`는 각 건을 기존 `MissionStatusChanger`의 `REQUIRES_NEW` 메서드에 맡긴다. | 수신자와 상태 검사 순서, 시작일 당일 승인, 만료 요청을 확인했다. 시작 및 만료 배치에서 첫 건이 실패하고 바깥 트랜잭션이 롤백되어도 뒤의 정상 건은 커밋됐다. [승인 테스트][mission-approval] [배치 트랜잭션 테스트][mission-batch] |
| 미션 상태 분류 (OCP) | 서비스와 쿼리에 중복되던 고정 상태 목록을 `MissionPhase.statuses()`로 모았다. JPA 목록, 건수, 존재 여부가 같은 상태 집합을 받는다. | 진행 중과 종료 목록이 집계, 존재 여부, 커서 결과와 맞는지 JPA에서 확인했다. [미션 영속성 테스트][mission-jpa] |
| 미션 성공과 실패 판정 (OCP) | `MissionProgressSnapshot`에서 키워드당 3문항으로 전체 문항 수를 계산한다. 성공은 실제로 푼 문항의 정답률을 확인하고 조기 실패는 전체 요구 문항의 허용 오답 수를 계산한다. 두 판정은 80% 기준을 공유한다. | 30문항 중 정답 24개, 오답 6개와 7개의 경계, 3문항은 3개 모두 필요하다는 조건을 확인했다. [판정 테스트][mission-judge] |
| 가족과 학습 기록 (DIP) | `FamilyRelationJpaRepository`가 학습 기록의 `MemberItem` 대신 가족 모듈의 `ConnectedChild`를 반환한다. `FamilyRelationQueryAdapter`에서 학습 기록용으로 변환한다. | 부모의 연결된 자녀와 닉네임을 조회하고 해제된 관계를 제외하는지 확인했다. [조회 어댑터 영속성 테스트][study-jpa] |
| 온보딩과 회원 (SRP, DIP) | `OnboardingService`의 `MemberService` 호출을 제거했다. `Member.completeOnboarding()`이 상태와 역할을 검사한 뒤 함께 갱신한다. 관계는 `SocialAccount`가 `Member`를 참조하는 방향으로 유지했다. | 역할 누락과 이미 활성인 회원의 오류 순서, 소셜 계정 없음, DB에서 읽은 회원의 실제 갱신을 확인했다. [온보딩 테스트][onboarding-test] [영속성 테스트][social-jpa] |
| 인증과 공통 JWT (SRP, DIP) | `JwtClaimExtractor`의 소셜 주체 변환을 인증의 `SocialSubject`로 옮겼다. 공통 JWT는 `JwtTokenProvider`가 서명하고 `JwtAuthenticationFactory`가 인증 객체를 만든다. | 기존 온보딩 주체와 만료 시간, 토큰 목적 검증, 토큰 역할 `PARENT`와 권한 `ROLE_PARENT`를 확인했다. [JWT 테스트][jwt-test] |
| 인증 요청 처리 (SRP, DIP) | 인증과 온보딩 컨트롤러가 입력 포트를 호출한다. `KakaoLoginAdapter`는 인가 URL을 구성하고 `LoginBridgeService`는 결과 저장과 소비를 맡는다. HTTP 세션과 리다이렉트는 컨트롤러가 처리한다. | 시작 시 세션 state와 302 위치, 콜백 후 state 제거, 브리지 키와 응답 JSON, 잘못된 요청의 오류 코드를 확인했다. [HTTP 테스트][auth-http] |

## P3 호출자별 포트와 영속성 경계

리스코프 치환(LSP)은 포트를 다른 구현으로 연결해도 호출자가 기대하는 결과와 오류 계약이 같아야 한다는 원칙이다. 로그인 결과 저장에서는 첫 소비, 재소비, 만료를 각각 확인한다.

| 항목 | 변경 전후 | 확인한 동작 |
| --- | --- | --- |
| 조회와 변경 계약 (ISP) | 미션의 목록과 집계, 상태 변경, 배치 조회를 각각 `MissionReadPort`, `MissionPersistencePort`, `MissionBatchPort`에 뒀다. 학습 이력 페이징은 `StudyRecordHistoryReadPort`로 분리했다. 일일 콘텐츠 조회는 시작, 출제, 제출 후 뉴스 조회, 이력에 필요한 포트로 나눴다. | 기존 어댑터를 재사용하면서 미션 분류 쿼리, 이력 페이징, 퀴즈 출제와 제출 결과를 확인했다. [미션 영속성 테스트][mission-jpa] [조회 동작 테스트][study-read] |
| 가족 초대와 연결 (SRP, DIP) | 초대 포트에는 `MemberId`를 넘긴다. `InvitationCodeRedisAdapter`가 기존 Redis 키와 값 형식을 유지한다. `FamilyRelationPersistenceAdapter`는 `saveAndFlush()`에서 중복 제약 위반을 기존 가족 오류로 변환한다. | 초대 발급, 재사용과 만료, 부모와 자녀의 연결 순서, 인원 제한, 재연결, 중복 오류를 확인했다. 기존 JSON의 `@class`에 든 클래스 이름도 호환 DTO에 유지했다. [초대 테스트][invitation-test] [Redis 형식 테스트][invitation-redis] [DB 중복 테스트][family-jpa] |
| 로그인 결과 저장 (DIP, LSP) | `RedisLoginBridgeStore`를 인프라로 옮겼다. Redis 7의 `GETDEL` 한 번으로 값을 가져오면서 삭제한다. | 첫 소비만 결과를 반환하고 재소비와 60초 만료 뒤에는 빈 결과를 돌려준다. 기존 Redis JSON도 읽는다. [브리지 저장소 테스트][bridge-test] |
| JPA 변환기 (DIP) | 엔티티가 인프라 변환기 6개를 직접 가리키던 `@Convert`를 제거했다. 퀴즈 시도의 두 JSON 필드는 `orm.xml`로, 콘텐츠의 네 값 타입은 자동 적용 변환기로 연결했다. | 퀴즈 ID와 답안 JSON, 보기 JSON, 콘텐츠 일차와 뉴스 및 문제 순번의 DB 값과 재조회를 확인했다. [JPA 매핑][orm] [학습 기록 영속성 테스트][study-jpa] |

## 구조와 완료 기준

변경 전 수치는 이슈 #1에서 가져왔다. 직접 의존은 위반 클래스 수로, 순환은 최상위 패키지 경로 수로 셌다. 학습 기록의 인프라 직접 참조는 퀴즈 시작과 대시보드의 2개에서 0개로 줄었다. 변경 후 운영 클래스는 ArchUnit 검사 16개를 통과했다. [공통 ArchUnit 규칙][architecture] [퀴즈 시작 전용 규칙][quiz-architecture]

| 규칙 | 변경 전 | 변경 후 |
| --- | ---: | ---: |
| `application → infrastructure` 직접 의존 | 6 | 0 |
| `application → presentation` 역참조 | 1 | 0 |
| `presentation → @Service` 직접 의존 | 4 | 0 |
| `presentation → infrastructure` 직접 의존 | 1 | 0 |
| `domain → infrastructure` 직접 의존 | 4 | 0 |
| 인프라 외부 Spring Data 저장소 | 1 | 0 |
| 최상위 패키지 순환 경로 | 4 | 0 |

| 이슈의 추가 완료 기준 | 확인 방법 |
| --- | --- |
| 기존에 위반이 없던 규칙 적용 | 도메인의 애플리케이션 및 표현 참조, 인프라의 표현 참조, 표현의 출력 포트 및 저장소 참조를 금지한다. 입력과 출력 포트 패키지에는 인터페이스만 허용한다. |
| 새 위반 방지와 순환 탐지 | 패키지 전체에 규칙을 적용했다. `slices().matching("com.oneco.backend.(*)..")`로 최상위 순환을 검사한다. |
| 아키텍처 검사와 CI 연결 | `main`과 `dev` 대상 PR의 CI가 `./gradlew build`에서 검사한다. 개발 배포 워크플로도 이미지 빌드 전에 같은 Gradle 작업을 실행한다. [기본 CI][main-ci] [개발 배포 CI][dev-ci] |
| 사용자 동작과 오류 코드 유지 | 퀴즈 재시도, 대시보드 진행률, 미션 승인과 목록, 가족 연결, 로그인과 온보딩의 정상 및 실패 경로를 위 테스트로 확인했다. |
| 포트 계약과 호출자 책임 | `QuizQueryPort`의 요청 순서와 누락 오류, `StudyRecordPersistencePort`의 빈 조회와 생성된 시도 ID를 JPA 어댑터에서 확인했다. [학습 기록 영속성 테스트][study-jpa] |

Java 17에서 아래 명령으로 구조 검사와 CI가 실행하는 전체 빌드를 재현할 수 있다.

```sh
cd oneco
./gradlew test --tests 'com.oneco.backend.architecture.*'
./gradlew build
```

최종 `./gradlew build --rerun-tasks`에서 전체 121개가 통과했다. 인증, 회원, 공통 JWT와 파싱 47개, 가족 17개, 학습 기록 20개, 미션 20개, Spring 컨텍스트 1개, ArchUnit 16개다. H2가 생성한 스키마의 `CREATE`와 `ALTER` 문 18개는 기준점과 일치했다.

빌드한 JAR에 H2 드라이버를 외부 클래스패스로 추가하고 `test` 프로필로 기동했다. JSON과 TEXT 컬럼이 예상대로 생성된 것을 확인한 뒤 앱을 종료했다. [테스트 프로필][test-profile]

격리된 복사본에서 `StartQuizAttemptService`에 `StudyRecordPersistenceAdapter` 클래스 참조를 한 줄 넣었다. CI와 같은 `./gradlew build`를 실행하자 공통 인프라 금지 규칙과 퀴즈 시작 전용 규칙이 실패했다. 임시 의존을 되돌린 뒤 같은 빌드가 통과했다. [공통 ArchUnit 규칙][architecture] [퀴즈 시작 전용 규칙][quiz-architecture]

JPA 테스트는 H2의 MySQL 호환 모드에서 실행했다. H2가 JDBC 문자열을 JSON 문자열로 한 번 더 감싸므로 답안 왕복 테스트에서만 `quiz_attempt.answers`를 `VARCHAR`로 바꿨다. Redis 검사는 실제 앱의 직렬화 설정과 모의 연결을 사용했다. 카카오 검사는 토큰 교환과 JWT 디코더를 모의하고 aud 검증을 별도로 확인했다. 운영 MySQL과 Redis, 카카오 실연동, GitHub PR의 검사 실행과 배포는 이번 로컬 검증 범위 밖이다. [테스트 프로필][test-profile] [학습 기록 영속성 테스트][study-jpa]

[quiz-start]: ../oneco/src/test/java/com/oneco/backend/StudyRecord/application/service/StartQuizAttemptServiceTest.java
[study-read]: ../oneco/src/test/java/com/oneco/backend/StudyRecord/application/service/StudyRecordReadBehaviorTest.java
[mission-read]: ../oneco/src/test/java/com/oneco/backend/mission/MissionReadServiceTest.java
[mission-response]: ../oneco/src/test/java/com/oneco/backend/mission/MissionControllerResponseTest.java
[kakao-test]: ../oneco/src/test/java/com/oneco/backend/auth/KakaoLoginAdapterTest.java
[auth-test]: ../oneco/src/test/java/com/oneco/backend/auth/AuthServiceTest.java
[refresh-test]: ../oneco/src/test/java/com/oneco/backend/auth/TokenReissueServiceTest.java
[social-jpa]: ../oneco/src/test/java/com/oneco/backend/auth/SocialAccountPersistenceTest.java
[quiz-submit]: ../oneco/src/test/java/com/oneco/backend/StudyRecord/application/service/QuizSubmissionBehaviorTest.java
[mission-approval]: ../oneco/src/test/java/com/oneco/backend/mission/MissionApprovalContractTest.java
[mission-batch]: ../oneco/src/test/java/com/oneco/backend/mission/MissionBatchTransactionTest.java
[mission-jpa]: ../oneco/src/test/java/com/oneco/backend/mission/MissionPersistenceContractTest.java
[mission-judge]: ../oneco/src/test/java/com/oneco/backend/mission/domain/judge/MissionJudgementTest.java
[study-jpa]: ../oneco/src/test/java/com/oneco/backend/StudyRecord/infrastructure/persistence/StudyRecordPersistenceContractTest.java
[onboarding-test]: ../oneco/src/test/java/com/oneco/backend/auth/OnboardingServiceTest.java
[jwt-test]: ../oneco/src/test/java/com/oneco/backend/global/security/jwt/JwtTokenProviderTest.java
[auth-http]: ../oneco/src/test/java/com/oneco/backend/auth/AuthControllerTest.java
[invitation-test]: ../oneco/src/test/java/com/oneco/backend/family/InvitationServiceTest.java
[invitation-redis]: ../oneco/src/test/java/com/oneco/backend/family/InvitationCodeRedisAdapterTest.java
[family-jpa]: ../oneco/src/test/java/com/oneco/backend/family/FamilyRelationPersistenceTest.java
[bridge-test]: ../oneco/src/test/java/com/oneco/backend/auth/RedisLoginBridgeStoreTest.java
[orm]: ../oneco/src/main/resources/META-INF/orm.xml
[architecture]: ../oneco/src/test/java/com/oneco/backend/architecture/ArchitectureTest.java
[quiz-architecture]: ../oneco/src/test/java/com/oneco/backend/architecture/StartQuizAttemptArchitectureTest.java
[main-ci]: ../.github/workflows/main.yml
[dev-ci]: ../.github/workflows/dev-live-gimin.yml
[test-profile]: ../oneco/src/test/resources/application-test.yml
