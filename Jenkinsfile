pipeline {
    agent any

    environment {
        MM_WEBHOOK_URL = "https://meeting.ssafy.com/hooks/tp6nyhio6iymdgqi17nmcrxh8r" 
    }

    stages {
        // [0단계] Git 정보 추출
        stage('Get Git Info') {
            steps {
                script {
                    env.GIT_AUTHOR = sh(script: "git log -1 --pretty=%an", returnStdout: true).trim()
                    env.GIT_MSG = sh(script: "git log -1 --pretty=%B", returnStdout: true).trim()
                    env.GIT_BRANCH_NAME = env.GIT_BRANCH.replace('origin/', '')
                }
            }
        }

        // [1단계] 백엔드 빌드
        // stage('Build Backend') {
        //     steps {
        //         dir('backend') { 
        //             echo '🐘 Spring Boot 빌드 시작...'
        //             sh 'chmod +x gradlew'
        //             sh './gradlew clean build -x test'
        //         }
        //     }
        // }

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

    // [결과 알림]
    post {
        success {
            script {
                // username과 icon_url을 추가했습니다. (메시지 내용은 기존과 동일)
                def msg = """{
                    "username": "Jenkins Bot",
                    "icon_url": "https://www.jenkins.io/images/logos/jenkins/Headshot.png",
                    "text": "✅ **[빌드 성공]** 🎉\\n- **프로젝트:** ${env.JOB_NAME}\\n- **브랜치:** ${env.GIT_BRANCH_NAME}\\n- **작성자:** ${env.GIT_AUTHOR}\\n- **커밋:** ${env.GIT_MSG}"
                }"""
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
        failure {
            script {
                // username과 icon_url을 추가했습니다. (메시지 내용은 기존과 동일)
                def msg = """{
                    "username": "Jenkins Bot",
                    "icon_url": "https://www.jenkins.io/images/logos/jenkins/Headshot.png",
                    "text": "❌ **[빌드 실패]** ㅠㅠ\\n- **프로젝트:** ${env.JOB_NAME}\\n- **브랜치:** ${env.GIT_BRANCH_NAME}\\n- **작성자:** ${env.GIT_AUTHOR}\\n- **로그확인:** ${env.BUILD_URL}console"
                }"""
                sh "curl -i -X POST -H 'Content-Type: application/json' -d '${msg}' ${MM_WEBHOOK_URL}"
            }
        }
    }
} // pipeline 끝