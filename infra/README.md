# 배포 (AWS, Terraform)

```
브라우저 ──HTTPS──▶ CloudFront (*.cloudfront.net)
                     ├─ /*     → S3 liecrack-web-…     (화면 빌드 결과, OAC로 CloudFront만 읽음)
                     └─ /api/* → EC2 :8080             (Spring, Docker. CloudFront IP 목록에서 온 요청만 받음)
GitHub Actions ─OIDC─▶ AWS 역할 liecrack-github-deploy (main 브랜치만, 저장소에 AWS 키 없음)
  frontend.yml: frontend/ 바뀜 → 비공개 S3 liecrack-assets-…에서 에셋 받아 빌드 → S3 업로드 → 캐시 비우기
  backend.yml:  backend/ 바뀜  → 테스트 → arm64 이미지 → ghcr.io/ryurain0309/liecrack-backend → SSM으로 EC2 교체
```

- 리전 서울(ap-northeast-2. AWS 조직의 리전 제한 SCP `AdvancedModeRegionRestrictionSecurityControlPolicy`의 `RegionFloor` 허용 목록에 서울을 더해 두었다. 기본은 시드니만 열려 있었다), EC2 `t4g.small`(Graviton) 한 대. 게임이 서버 메모리에 있어 한 대여야 하고, **백엔드를 교체하면 진행 중인 게임은 사라진다**.
- AI는 `prod` 프로필로 Claude Developer API 직접(`ANTHROPIC_API_KEY`). 키는 SSM Parameter Store(SecureString)에 두고 EC2가 배포 때 읽는다. Terraform은 이름만 알아서 상태 파일에 키가 남지 않는다.
- SSH 포트는 열지 않는다. 서버 접속은 `aws ssm start-session --target <인스턴스 ID>`.
- 상태 파일(`terraform.tfstate`)은 이 폴더에만 있다(저장소에 올리지 않음). 잃어버리면 Terraform이 만든 자원을 잊으니 백업해 둔다.

## 처음 한 번

```bash
aws login                          # 또는 aws configure (루트 계정 키는 쓰지 않는다)
cd infra
terraform init
terraform apply                    # 계정에 GitHub OIDC 공급자가 이미 있으면 -var create_github_oidc_provider=false

# 1) Anthropic 키 넣기(화면에 보이지 않게 입력)
read -rs KEY && aws ssm put-parameter --name /liecrack/anthropic-api-key --type SecureString --value "$KEY" && unset KEY

# 2) 구매 에셋 원본 올리기(비공개 버킷)
aws s3 sync ../assets "s3://$(terraform output -json github_variables | jq -r .ASSETS_BUCKET)" --exclude ".DS_Store"

# 3) GitHub 저장소 변수(비밀값 아님)
terraform output -json github_variables | jq -r 'to_entries[] | "\(.key) \(.value)"' |
  while read -r k v; do gh variable set "$k" --body "$v" --repo RyuRain0309/liecrack; done
```

4) GitHub Actions에서 **backend** 워크플로를 실행(Run workflow)한다. 이미지가 처음 올라가면 GHCR 패키지는 비공개라 EC2가 받지 못한다.
   GitHub → 프로필 → Packages → `liecrack-backend` → Package settings → Change visibility → **Public** 으로 바꾸고 backend를 다시 실행한다(한 번만).
5) **frontend** 워크플로를 실행한다. `terraform output site_url`이 게임 주소다.

## 평소

main에 push하면 바뀐 쪽만 배포된다(문서만 바뀌면 아무것도 안 함). 급하면 Actions 화면에서 직접 실행한다.

## 비용(대략, 서울)

| 항목 | 월 |
|---|---|
| EC2 t4g.small(상시) + 20GB gp3 | 약 $17 |
| 공인 IPv4(고정 IP) | 약 $3.6 |
| CloudFront | 무료 한도(월 1TB·1천만 요청) 안 |
| S3, SSM | 거의 0 |
| Anthropic API | 사용량만큼. **콘솔에서 월 한도를 걸어 둔다** |

내려 두려면 `terraform destroy`(에셋 버킷은 버전이 남아 있어 비운 뒤 지워진다).
