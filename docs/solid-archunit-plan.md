# Oneco 1차 리팩토링 설계안

이 문서는 초기 설계안이다. 구현과 검증 결과는 [리팩토링 결과](solid-archunit-report.md)에 기록했다.

**첫 목표는 퀴즈 시작과 홈 대시보드의 동작을 유지하면서 `StudyRecord.application`의 인프라 직접 참조를 2개 클래스에서 0개로 줄이는 것이다.** 기존 테스트부터 복구하고, 같은 의존성이 다시 들어오면 PR 검사가 실패하도록 만든다.

현재 [아키텍처 그림](imgs/oneco-software-arch.png)과 [카테고리 조회 서비스](../oneco/src/main/java/com/oneco/backend/category/application/service/GetCategoriesService.java)를 기준으로 삼는다. 단일 Gradle 모듈과 도메인별 패키지 구조를 유지한다. 이번 리팩토링에서는 API 응답, DB 스키마, JPA 매핑을 바꾸지 않는다.

## 작업 순서

| 순서                | 변경 범위                                                                                                           | 완료 기준                                                               |
| ------------------- | ------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------- |
| 1. 테스트 복구      | JJWT 사용법, 테스트 데이터, 목 객체, 예외와 역할 기대값을 정리한다. 카카오 오류 응답 매핑은 별도 수정으로 분리한다. | `compileTestJava` 성공, 기존 단위 테스트 27개 통과                      |
| 2. ArchUnit과 CI    | 테스트 의존성을 추가하고 현재 통과하는 공통 규칙 5개를 적용한다.                                                    | PR에서 단위 테스트와 구조 검사가 실행되고 위반 시 빌드 실패             |
| 3. 학습 기록 조회   | 동작 테스트 9개를 먼저 작성한다. 퀴즈 시작과 대시보드의 의존성을 순서대로 교체한 뒤 전용 규칙을 추가한다.           | 두 서비스의 인프라 직접 참조 2개 → 0개, 기존 27개와 신규 15개 모두 통과 |
| 4. 도메인 책임 정리 | 재시도 문제 선택과 남은 횟수 계산을 도메인에 맡긴다.                                                                | 시작과 제출의 상태, 오류 코드, 문제 순서, 남은 횟수가 변경 전과 일치    |

### 1. 먼저 신뢰할 수 있는 테스트를 만든다

기준은 `dev`의 `1768761`, Java 17, Gradle 8.14.3이다. 운영 코드는 컴파일되지만 [현재 빌드](../oneco/build.gradle)의 JJWT 0.13.0에서 테스트 4개 파일에 컴파일 오류 15건이 발생한다. `--tests`로 특정 테스트를 선택해도 테스트 소스 전체의 컴파일이 먼저 실행된다.

- `OnboardingServiceTest`, `TokenReissueServiceTest`, `JwtClaimExtractorTest`, `JwtTokenProviderTest`에서 빌더로 클레임을 완성한다. 예를 들어 `Jwts.claims().subject("42").build()`로 생성한다.
- 이 문법만 바꾼 임시 복사본에서 기존 단위 테스트 27개 중 8개가 실패했다. 아래와 같이 원인을 나눠 처리한다.

| 실패                     | 확인할 계약                                                                                                                                                                                                               |
| ------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 회원 조회 2건            | `MemberServiceTest`가 실제 주입 대상인 `MemberPersistencePort`를 모의하도록 수정한다.                                                                                                                                     |
| 로그인·온보딩·재발급 3건 | 활성 회원에 가족 역할을 설정하고 토큰 생성 인자를 확인한다. 재발급 테스트에는 회원 조회 응답을 제공한다.                                                                                                                  |
| JWT 2건                  | 헤더 누락 시 `JwtAuthenticationException`과 오류 코드를 확인한다. 토큰의 `PARENT` 값과 인증 객체의 `ROLE_PARENT` 권한을 각각 검증한다.                                                                                    |
| 카카오 응답 파싱 1건     | [기존 응답 예제](../oneco/src/test/java/com/oneco/backend/global/feign/FeignResponseParserTest.java)의 `error_description`을 유지한다. 실제 ObjectMapper 설정을 확인한 뒤 DTO의 명시적 필드 매핑을 별도 `fix`로 검토한다. |

### 2. 의존 방향을 CI에서 검사한다

아래 화살표는 소스 코드가 참조하는 방향이다. 구현체에서 인터페이스로 향하는 화살표는 구현 관계를 뜻한다.

```text
Controller → 입력 포트(UseCase) ← Service → 도메인 객체
                                  Service → 출력 포트 ← Adapter → JPA Repository
```

서비스가 트랜잭션과 호출 순서를 관리한다. 도메인 객체가 상태 변경 조건을 지킨다. 어댑터가 쿼리와 영속화를 담당한다. HTTP 응답 변환은 표현 계층에서 처리한다.

[ArchUnit의 JUnit 5 지원](https://www.archunit.org/userguide/html/000_Index.html#_installation)을 이용한다. `oneco/build.gradle`의 `dependencies`에 `testImplementation 'com.tngtech.archunit:archunit-junit5:1.5.1'`을 추가한다. 기존 `useJUnitPlatform()`을 그대로 쓴다.

| 적용 시점     | 검사할 규칙                                                                                                                               |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| 즉시          | 도메인은 애플리케이션 계층과 표현 계층에 의존하지 않는다.                                                                                 |
| 즉시          | `application.port.in`과 `application.port.out`에는 인터페이스만 둔다. `port.dto`는 이 규칙에서 제외한다.                                  |
| 즉시          | 표현 계층은 출력 포트나 `infrastructure.persistence`를 직접 참조하지 않는다.                                                              |
| 즉시          | 표현 계층은 Spring Data `Repository` 타입을 직접 참조하지 않는다. 저장소가 `mission.infrastructure`처럼 상위 패키지에 있는 경우도 잡는다. |
| 즉시          | 인프라 계층은 표현 계층에 의존하지 않는다.                                                                                                |
| 3단계 완료 시 | `StudyRecord.application`은 어느 도메인의 `infrastructure`나 `presentation`에도 의존하지 않는다.                                          |

<details>
<summary>임시 복사본에서 검증한 ArchitectureTest 예시</summary>

`oneco/src/test/java/com/oneco/backend/architecture/ArchitectureTest.java`에 둔다. 마지막 규칙은 3단계에서 추가한다. [운영 클래스만 분석](https://www.archunit.org/userguide/html/000_Index.html#_junit_integration)하므로 Spring 컨텍스트나 DB를 띄우지 않는다.

```java
package com.oneco.backend.architecture;

import com.oneco.backend.OnecoApplication;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.data.repository.Repository;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packagesOf = OnecoApplication.class, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    @ArchTest
    static final ArchRule domainDoesNotUseApplicationOrPresentation =
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application..", "..presentation..");

    @ArchTest
    static final ArchRule portsAreInterfaces =
        classes().that().resideInAnyPackage("..application.port.in..", "..application.port.out..")
            .should().beInterfaces();

    @ArchTest
    static final ArchRule presentationDoesNotUsePersistence =
        noClasses().that().resideInAPackage("..presentation..")
            .should().dependOnClassesThat().resideInAnyPackage("..application.port.out..", "..infrastructure.persistence..");

    @ArchTest
    static final ArchRule presentationDoesNotUseRepositories =
        noClasses().that().resideInAPackage("..presentation..")
            .should().dependOnClassesThat().areAssignableTo(Repository.class);

    @ArchTest
    static final ArchRule infrastructureDoesNotUsePresentation =
        noClasses().that().resideInAPackage("..infrastructure..")
            .should().dependOnClassesThat().resideInAPackage("..presentation..");

    @ArchTest
    static final ArchRule studyApplicationUsesPorts =
        noClasses().that().resideInAPackage("..StudyRecord.application..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "..presentation..");
}
```

</details>

[기본 CI](../.github/workflows/main.yml)와 [개발 배포 CI](../.github/workflows/dev-live-gimin.yml)는 현재 `./gradlew build -x test`를 실행한다. 두 워크플로 모두 이미지 빌드와 배포 전에 테스트를 통과하게 한다. `main`과 `dev`의 PR 검사도 필수 체크로 지정한다.

- `@SpringBootTest`인 [contextLoads](../oneco/src/test/java/com/oneco/backend/OnecoApplicationTests.java)에 `@Tag("integration")`을 붙인다. 기본 프로필이 `local`이므로 테스트 프로필과 격리된 DB·Redis 환경을 준비한다.
- 기본 `test`는 통합 태그를 제외하고 단위 테스트와 ArchUnit을 실행한다. `integrationTest`는 같은 테스트 클래스와 런타임 클래스패스에서 통합 태그만 실행하도록 구성한다. CI에서는 `./gradlew build`와 `./gradlew integrationTest`의 결과를 따로 확인한다.
- 아키텍처만 확인할 때는 `oneco/`에서 `./gradlew test --tests 'com.oneco.backend.architecture.*'`를 쓴다. 최초 도입 시에는 금지한 의존성을 한 번 다시 넣어 검사 실패를 확인한 뒤 되돌린다.

### 3. 퀴즈 시작과 홈 대시보드를 먼저 바꾼다

1. [StartQuizAttemptService](../oneco/src/main/java/com/oneco/backend/StudyRecord/application/service/StartQuizAttemptService.java)는 조회할 때 구현체를, 저장할 때 포트를 사용한다. [기존 포트](../oneco/src/main/java/com/oneco/backend/StudyRecord/application/port/out/StudyRecordPersistencePort.java)에 `findByIdWithAttempts`가 이미 있다. 조회도 이 포트를 사용하고 구현체 필드와 import를 삭제한다. 쿼리와 저장 후 `flush`는 유지한다.
2. [GetHomeDashboardService](../oneco/src/main/java/com/oneco/backend/StudyRecord/application/service/GetHomeDashboardService.java)는 JPA 저장소를 직접 호출한다. 다른 대시보드 조회 포트와 같은 위치에 `HomeDashboardStudyRecordReadPort`를 두고 필요한 조회 한 개만 노출한다. [기존 어댑터](../oneco/src/main/java/com/oneco/backend/StudyRecord/infrastructure/persistence/StudyRecordPersistenceAdapter.java)가 이 포트도 구현해 현재 쿼리에 위임한다.

| 동작 테스트   | 변경 전후에 확인할 내용                                                                                                                                    |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 퀴즈 시작 2건 | 최초 시작은 문제 순서와 저장된 시도 ID, 남은 횟수 1을 반환한다. 재시도는 첫 시도의 문제 ID와 순서를 재사용하고 남은 횟수 0을 반환한다.                     |
| 퀴즈 거절 5건 | 기록 없음, 다른 소유자, 진행 중, 이미 통과, 최종 실패를 각각 확인한다. 오류 코드와 HTTP 상태를 보존하고 저장 호출이 없어야 한다.                           |
| 대시보드 2건  | 부모가 조회해도 자녀 기록을 사용한다. 토요일에는 금요일 콘텐츠가 열리고 다음 월요일은 잠겨 있어야 한다. 최신 미션이 없으면 `MISSION_NOT_FOUND`를 반환한다. |

**주의할 회귀 사례** — 진행 중인 퀴즈를 다시 시작하면 서비스는 `INVALID_STUDY_STATUS`(`STUDY_409_1`)를 반환한다. [도메인 메서드](../oneco/src/main/java/com/oneco/backend/StudyRecord/domain/studyRecord/StudyRecord.java)를 바로 호출하면 `QUIZ_ALREADY_STARTED`(`STUDY_409_2`)가 발생한다. HTTP 상태는 둘 다 409다. 검증을 합치기 전에 외부 오류 코드까지 테스트한다.

### 4. SOLID를 코드 리뷰와 테스트에 적용한다

ArchUnit은 의존 방향과 타입을 검사한다. 객체가 상태를 스스로 보호하는지, 구현을 교체해도 결과가 같은지는 코드 리뷰와 동작 테스트로 확인한다.

퀴즈 시작 서비스의 `sr.getAttempts().get(0).getQuizIds()`는 시도 목록의 내부 구조를 드러낸다. `StudyRecord.retryQuizIds()`가 재시도 가능 여부와 첫 시도 존재 여부를 확인한 뒤 문제 ID를 순서대로 반환하게 한다. 서비스는 이 ID로 문제를 조회한다. 시작과 [제출](../oneco/src/main/java/com/oneco/backend/StudyRecord/application/service/SubmitQuizSubmissionService.java)에 중복된 `2 - attemptNo`는 [AttemptNo](../oneco/src/main/java/com/oneco/backend/StudyRecord/domain/quizAttempt/AttemptNo.java)의 `remainingAttempts()`로 모은다. 현재 첫 시도에 통과해도 계산값은 1이므로 실제 재시도 가능 여부와 구분한다.

| 원칙                 | 이 코드에서의 판단 기준                                                                                                      | 확인 방법                                                                       |
| -------------------- | ---------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------- |
| 단일 책임(SRP)       | 서비스는 조회·저장 순서를, `StudyRecord`는 시작 가능 여부와 상태 전이를 책임진다.                                            | 도메인 단위 테스트로 첫 실패, 재시도, 통과, 최종 실패를 검증한다.               |
| 개방·폐쇄(OCP)       | 퀴즈 조회 방식을 추가할 때 기존 `QuizQueryPort`의 새 구현을 연결할 수 있다.                                                  | 조회 방식이 바뀌어도 시작 서비스와 도메인 코드를 수정할 필요가 없는지 검토한다. |
| 리스코프 치환(LSP)   | 저장 포트 구현체가 바뀌어도 기록이 없으면 `Optional.empty()`를 반환하고, 시도 번호순 조회와 저장 후 생성 ID 반환을 보장한다. | 실제 JPA 어댑터에 같은 계약을 검증하는 DB 통합 테스트를 둔다.                   |
| 인터페이스 분리(ISP) | 대시보드는 학습 기록 조회에 필요한 메서드만 안다.                                                                            | 읽기 전용 포트로 서비스를 구성해 테스트한다.                                    |
| 의존 역전(DIP)       | 서비스는 포트에 의존하고 어댑터가 포트를 구현한다.                                                                           | ArchUnit으로 패키지 의존 방향을 검사한다.                                       |

## 이후 적용 범위

현재 운영 바이트코드에 규칙을 적용한 결과다. 클래스 수는 같은 타입을 참조하는 필드, 생성자, 메서드를 한 클래스로 집계했다. 규칙 간에는 중복이 있다.

| 규칙 후보                             | 현재 상태                                       | 다음 작업                                                                                                                                                                                                                                                                                                                          |
| ------------------------------------- | ----------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 애플리케이션 → 인프라 금지            | 6개 클래스                                      | 학습 기록 2개를 정리하면 `MissionReadService`, `AuthService`, `KakaoOidcService`, `TokenReissueService`가 남는다.                                                                                                                                                                                                                  |
| 애플리케이션 → 표현 계층 금지         | `MissionReadService` 1개                        | 회원 닉네임 조회를 포트로 옮긴다. 조회 결과를 애플리케이션 DTO로 반환하고 컨트롤러에서 응답으로 변환한다.                                                                                                                                                                                                                          |
| 표현 계층 → `@Service` 직접 참조 금지 | 컨트롤러 4개                                    | 미션 조회, 학습 이력, 인증, 온보딩 순으로 호출자가 필요한 입력 포트를 정의한다.                                                                                                                                                                                                                                                    |
| Spring Data 저장소를 인프라에 배치    | `auth.domain.oauth.SocialAccountRepository` 1개 | 인증 서비스가 사용하는 조회·저장 계약을 먼저 분리한다. 패키지 이름으로만 검사하면 이 의존성을 놓친다.                                                                                                                                                                                                                              |
| 도메인 → 인프라 금지                  | 엔티티 4개가 JPA 변환기 6개 참조                | 기존 데이터의 직렬화·역직렬화 테스트를 확보하고 매핑 경계를 결정한다.                                                                                                                                                                                                                                                              |
| 최상위 패키지 순환 금지               | 순환 경로 4개                                   | `family ↔ StudyRecord`부터 끊는다. [가족 조회 쿼리](../oneco/src/main/java/com/oneco/backend/family/infrastructure/persistence/FamilyRelationJpaRepository.java)의 반환 타입과 JPQL 생성자에 가족 모듈의 조회 결과를 사용하고 학습 기록 어댑터에서 `MemberItem`으로 변환한다. 나머지 3개는 `auth`, `member`, `global` 사이에 있다. |

위반이 0인 범위부터 일반 규칙을 적용한다. 여러 PR에 걸쳐 고치는 전역 규칙은 [FreezingArchRule](https://www.archunit.org/userguide/html/000_Index.html#_freezing_arch_rules)로 기존 위반만 기록할 수 있다. 이때 기준 파일을 버전 관리하고 CI에서는 생성과 재동결을 금지한다. 수정한 위반은 같은 PR에서 기준 파일에서도 제거한다. 0건이 되면 일반 규칙으로 전환한다.

## 검증 범위

임시 복사본에서 구조 변경 전에는 동작 테스트 9개와 공통 규칙 5개가 통과했고 학습 기록 전용 규칙이 실패했다. 두 의존성을 교체한 후 15개 모두 통과했다. 기존 단위 테스트의 데이터와 기대값을 조정하고 카카오 DTO에 필드 매핑을 명시한 뒤에는 총 42개가 통과했다. 이 결과는 설계 검증용이며 저장소에 해당 변경을 적용하지 않았다. Spring 컨텍스트, 실제 DB·Redis, 배포 워크플로는 검증 범위에 포함하지 않았다.
