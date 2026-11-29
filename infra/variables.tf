variable "name" {
  description = "자원 이름 앞에 붙는 프로젝트 이름"
  type        = string
  default     = "liecrack"
}

variable "region" {
  description = "AWS 리전(시드니. 이 계정의 조직 정책이 시드니만 허용한다)"
  type        = string
  default     = "ap-southeast-2"
}

variable "github_repo" {
  description = "배포 권한을 줄 GitHub 저장소(owner/name). 이 저장소의 main 브랜치 Actions만 역할을 빌릴 수 있다"
  type        = string
  default     = "RyuRain0309/liecrack"
}

variable "create_github_oidc_provider" {
  description = "계정에 GitHub OIDC 공급자(token.actions.githubusercontent.com)가 아직 없으면 true. 이미 있으면 false"
  type        = bool
  default     = true
}

variable "instance_type" {
  description = "백엔드 EC2 크기(Graviton, arm64)"
  type        = string
  default     = "t4g.small"
}

variable "backend_image" {
  description = "백엔드 컨테이너 이미지(GHCR). 배포 때 태그만 바꿔 끼운다"
  type        = string
  default     = "ghcr.io/ryurain0309/liecrack-backend"
}

variable "anthropic_key_parameter" {
  description = "Anthropic API 키를 담은 SSM Parameter Store 이름(SecureString). 값은 Terraform 밖에서 넣는다(상태 파일에 남지 않게)"
  type        = string
  default     = "/liecrack/anthropic-api-key"
}
