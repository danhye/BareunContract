pipeline {
    agent any

    environment {
        // ⭐ 본인 팀 Mattermost 웹훅 주소 (아까 주신 주소 그대로 넣었습니다)
        MM_WEBHOOK_URL = "https://meeting.ssafy.com/hooks/tp6nyhio6iymdgqi17nmcrxh8r" 
    }

    stages {
        // [0단계] Git 정보 추출 (누가, 어떤 브랜치에서 보냈나?)
        stage('Get Git Info') {
            steps {
                script {
                    // Git 명령어로 작성자, 커밋메시지, 브랜치 정보를 가져와서 변수에 저장
                    env.GIT_AUTHOR = sh(script: "git log -1 --pretty=%an", returnStdout: true).trim()
                    env.GIT_MSG = sh(script: "git log -1 --pretty=%B", returnStdout: true).trim()
                    env.GIT_BRANCH_NAME = sh(script: "git rev-parse --abbrev-ref HEAD", returnStdout: true).trim()
                }
            }
        }

        // [1단계] 백엔드 빌드 (backend 폴더로 이동해서 수행)
        stage('Build Backend') {
            steps {
                // 이미지에 보이는 'backend' 폴더 안으로 들어갑니다
                dir('backend') { 
                    echo '🐘 Spring Boot 빌드 시작...'
                    
                    // 1. 실행 권한 부여 (필수)
                    sh 'chmod +x gradlew'
                    
                    // 2. 클린 후 빌드 (테스트는 시간 절약을 위해 생략: -x test)
                    sh './gradlew clean build -x test'
                }
            }
        }

        // [2단계] 프론트엔드 빌드 (구조상 frontend 폴더가 보여서 준비해둠)
        // 필요하면 아래 /* 와 */ 를 지우고 사용하세요!
        /*
        stage('Build Frontend') {
            steps {
                dir('frontend') {
                    echo '⚛️ Frontend 빌드 시작...'
                    sh 'npm install'
                    sh 'npm run build'
                }
            }
        }
        */
    }

    // [결과 알림] 성공/실패 여부를 Mattermost로 전송
    post {
        success {
            script {
                def msg = """{"text": "✅ **[빌드 성공]** 🎉\\n- **프로젝트:** ${env.JOB_NAME}\\n- **브랜치:** ${env.GIT_BRANCH_NAME}\\n- **작성자:** ${env.GIT_AUTHOR}\\n- **커밋:** ${env.GIT_MSG}"}"""
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
        failure {
            script {
                def msg = """{"text": "❌ **[빌드 실패]** ㅠㅠ\\n- **프로젝트:** ${env.JOB_NAME}\\n- **브랜치:** ${env.GIT_BRANCH_NAME}\\n- **작성자:** ${env.GIT_AUTHOR}\\n- **로그확인:** ${env.BUILD_URL}console"}"""
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
    }
}