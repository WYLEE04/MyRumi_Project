🏠 MyRumi (마이루미): 시니어 고립 예방 및 생활 지원을 위한 AI 기반 케어 서비스
제1회 Google-아주대학교 AI융합캡스톤디자인 대회 출품, 아주대학교 미디어프로젝트 출품


🌟 프로젝트 개요 (Project Overview)
MyRumi는 고령화 사회의 독거노인 고립 문제와 돌봄 인력 부족을 해결하기 위해 개발된 시니어 특화 AI 에이전트입니다. 사용자의 정서, 행동, 일정 데이터를 통합 분석하여 정서적 교감(Connect), 기억 보조(Memory), 생활 보호(Care)를 동시에 제공합니다.

🏗️ 시스템 아키텍처 (System Architecture)
본 프로젝트는 확장성과 도메인 특화를 위해 **Spring Boot(운영)**와 **FastAPI(추론)**를 분리

1. Backend Server (Spring Boot)

관리 중심: 사용자 프로필, 온보딩 데이터, 일일 일정, 대화 이력의 영속성 관리.

데이터 오케스트레이션: MySQL에 저장된 복합 데이터를 가공하여 AI 서버에 최적화된 Context 주입.

알림 엔진: AI가 분석한 위험 신호를 수신하여 보호자/기관에 실시간 Push 알림 발송.

2. AI Inference Server (FastAPI)

추론 중심: LangChain 기반의 고도화된 대화 생성 및 감정 분석.

CMC 프레임워크 설계: 사용자의 의도를 분석하여 세 가지 핵심 모듈로 라우팅.

Connect: 말투와 표현을 분석하여 가족 및 사회적 연결 촉진.

Memory: 반복 질문 대응 및 개인화된 일정/복약 리마인드.

Care: 부정 감정 및 위험 징후 포착 시 긴급 대응 로직 가동.

🧠 핵심 기술 및 차별점 (Technical Key Points)

CMC(Connect-Memory-Care) 프레임워크 기반 설계

LangGraph를 활용하여 대화의 흐름을 구조화했습니다. 단순한 일회성 답변이 아니라, Intent Node에서 의도를 분류하고 각 Subgraph(Connect, Memory, Care)로 연결하여 전문화된 피드백을 제공합니다.

TTS 기술을 사용하여 음성으로 챗봇과 대화가 가능하도록 하였습니다. 

📁 프로젝트 구조  (Project Structure)
Plaintext
.
├── myrumi-backend          # Spring Boot 기반 메인 서버 (Data & Orchestration)
│   ├── domain/conversation # 대화 컨텍스트 구성 및 AI 서버 통신
│   └── domain/schedule     # 시니어 맞춤형 일정 관리 로직
└── MyRumi-ChatAI-main      # FastAPI 기반 AI 서버 (Intelligence & Reasoning)
    ├── app/graph           # LangGraph 기반 CMC 모듈형 구조 설계
    └── main.py             # 하이브리드 추론 엔드포인트
