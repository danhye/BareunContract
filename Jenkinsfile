pipeline {
    agent any

    environment {
        // 여기에 본인 팀 Mattermost 웹훅 주소를 넣으세요
        MM_WEBHOOK_URL = "https://meeting.ssafy.com/hooks/tp6nyhio6iymdgqi17nmcrxh8r" 
    }

    stages {
        // [1단계] 빌드 (어떤 브랜치든 일단 빌드는 성공해야 함)
        stage('Build') {
            steps {
                echo ' 빌드를 시작합니다...'
                // 프로젝트에 맞는 빌드 명령어를 쓰세요 (아래 중 택 1)
                
                // Spring Boot (Backend)의 경우:
                // sh 'chmod +x gradlew'
                // sh './gradlew clean build'
                
                // Vue/React (Frontend)의 경우:
                // sh 'npm install'
                // sh 'npm run build'

                sh 'echo "빌드 명령어 실행됨 (테스트용)"' 
            }
        }

        // [2단계] CI - 테스트 (develop 브랜치일 때만 실행)
        stage('CI - Test') {
            when {
                expression { return env.GIT_REF == 'refs/heads/develop' }
            }
            steps {
                echo ' Develop 브랜치 감지: 테스트를 수행합니다.'
                // sh './gradlew test'
            }
        }

        // [3단계] CD - 배포 (master 브랜치일 때만 실행)
        stage('CD - Deploy') {
            when {
                expression { return env.GIT_REF == 'refs/heads/master' }
            }
            steps {
                echo ' Master 브랜치 감지: 배포를 시작합니다!'
                
                // [배포 스크립트 예시]
                // 1. 기존 서버 종료
                // 2. 백그라운드 실행 (nohup)
                sh 'echo "배포 스크립트 실행됨 (테스트용)"'
            }
        }
    }

    // [알림] 성공/실패 여부를 Mattermost로 전송
    post {
        success {
            script {
                def msg = '{"text": " [Jenkins] 빌드/배포 성공! (' + env.GIT_REF + ')"}'
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
        failure {
            script {
                def msg = '{"text": " [Jenkins] 빌드 실패... 젠킨스 로그를 확인하세요."}'
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
    }
}