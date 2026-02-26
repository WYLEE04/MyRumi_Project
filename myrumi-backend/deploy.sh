#!/bin/bash

# MyRumi Backend EC2 배포 스크립트
# 사용법: ./deploy.sh

set -e

echo "================================"
echo "MyRumi Backend 배포 시작"
echo "================================"

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 1. EC2 인스턴스 정보 확인
echo -e "\n${YELLOW}[1/8] EC2 인스턴스 정보 확인...${NC}"
if [ -z "$EC2_HOST" ]; then
    echo -e "${RED}ERROR: EC2_HOST 환경변수가 설정되지 않았습니다.${NC}"
    echo "사용법: export EC2_HOST=ec2-user@your-ec2-ip"
    exit 1
fi
echo -e "${GREEN}EC2 Host: $EC2_HOST${NC}"

# 2. SSH 키 확인
echo -e "\n${YELLOW}[2/8] SSH 키 확인...${NC}"
if [ -z "$SSH_KEY" ]; then
    echo -e "${RED}ERROR: SSH_KEY 환경변수가 설정되지 않았습니다.${NC}"
    echo "사용법: export SSH_KEY=/path/to/your-key.pem"
    exit 1
fi
if [ ! -f "$SSH_KEY" ]; then
    echo -e "${RED}ERROR: SSH 키 파일을 찾을 수 없습니다: $SSH_KEY${NC}"
    exit 1
fi
echo -e "${GREEN}SSH Key: $SSH_KEY${NC}"

# 3. 로컬 빌드
echo -e "\n${YELLOW}[3/8] 로컬에서 Gradle 빌드 중...${NC}"
./gradlew clean bootJar -x test
echo -e "${GREEN}빌드 완료!${NC}"

# 4. 배포 디렉토리 생성
echo -e "\n${YELLOW}[4/8] EC2에 배포 디렉토리 생성...${NC}"
ssh -i "$SSH_KEY" "$EC2_HOST" "mkdir -p ~/myrumi-backend/nginx"

# 5. 파일 전송
echo -e "\n${YELLOW}[5/8] 파일 EC2로 전송 중...${NC}"
scp -i "$SSH_KEY" Dockerfile "$EC2_HOST:~/myrumi-backend/"
scp -i "$SSH_KEY" docker-compose.yml "$EC2_HOST:~/myrumi-backend/"
scp -i "$SSH_KEY" .env.example "$EC2_HOST:~/myrumi-backend/"
scp -i "$SSH_KEY" nginx/nginx.conf "$EC2_HOST:~/myrumi-backend/nginx/"
scp -i "$SSH_KEY" build/libs/*.jar "$EC2_HOST:~/myrumi-backend/"
echo -e "${GREEN}파일 전송 완료!${NC}"

# 6. Docker 설치 (필요한 경우)
echo -e "\n${YELLOW}[6/8] Docker 확인 및 설치...${NC}"
ssh -i "$SSH_KEY" "$EC2_HOST" << 'ENDSSH'
    if ! command -v docker &> /dev/null; then
        echo "Docker 설치 중..."
        sudo yum update -y
        sudo yum install -y docker
        sudo service docker start
        sudo usermod -a -G docker $USER
        
        # Docker Compose 설치
        sudo curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
        sudo chmod +x /usr/local/bin/docker-compose
        echo "Docker 설치 완료!"
    else
        echo "Docker가 이미 설치되어 있습니다."
    fi
ENDSSH
echo -e "${GREEN}Docker 준비 완료!${NC}"

# 7. 환경 변수 설정 안내
echo -e "\n${YELLOW}[7/8] 환경 변수 설정 확인...${NC}"
ssh -i "$SSH_KEY" "$EC2_HOST" << 'ENDSSH'
    cd ~/myrumi-backend
    if [ ! -f .env ]; then
        echo "⚠️  .env 파일이 없습니다. .env.example을 복사하여 .env를 생성하세요."
        echo "   1. .env.example을 .env로 복사"
        echo "   2. 실제 값으로 수정"
        echo ""
        echo "실행 명령:"
        echo "   cd ~/myrumi-backend"
        echo "   cp .env.example .env"
        echo "   nano .env  # 또는 vi .env"
        exit 1
    fi
ENDSSH

if [ $? -ne 0 ]; then
    echo -e "${RED}환경 변수 파일이 설정되지 않았습니다.${NC}"
    echo -e "${YELLOW}EC2에 접속하여 .env 파일을 설정한 후 다시 실행하세요.${NC}"
    exit 1
fi

# 8. Docker Compose로 실행
echo -e "\n${YELLOW}[8/8] Docker Compose로 애플리케이션 시작...${NC}"
ssh -i "$SSH_KEY" "$EC2_HOST" << 'ENDSSH'
    cd ~/myrumi-backend
    
    # 기존 컨테이너 중지 및 제거
    docker-compose down
    
    # 이미지 빌드 및 컨테이너 시작
    docker-compose up -d --build
    
    # 로그 확인
    echo ""
    echo "컨테이너 상태:"
    docker-compose ps
    
    echo ""
    echo "애플리케이션 로그 (Ctrl+C로 종료):"
    docker-compose logs -f --tail=50 spring-boot
ENDSSH

echo -e "\n${GREEN}================================${NC}"
echo -e "${GREEN}배포 완료!${NC}"
echo -e "${GREEN}================================${NC}"
echo ""
echo "접속 정보:"
echo "  - API: http://<EC2-IP>:80"
echo "  - Health Check: http://<EC2-IP>:80/actuator/health"
echo "  - Swagger: http://<EC2-IP>:80/swagger-ui/index.html"
echo ""
echo "유용한 명령어:"
echo "  - 로그 확인: ssh -i $SSH_KEY $EC2_HOST 'cd ~/myrumi-backend && docker-compose logs -f spring-boot'"
echo "  - 재시작: ssh -i $SSH_KEY $EC2_HOST 'cd ~/myrumi-backend && docker-compose restart'"
echo "  - 중지: ssh -i $SSH_KEY $EC2_HOST 'cd ~/myrumi-backend && docker-compose down'"