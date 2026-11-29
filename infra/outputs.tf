output "site_url" {
  description = "게임 주소"
  value       = "https://${aws_cloudfront_distribution.site.domain_name}"
}

# 아래 값은 GitHub 저장소 변수(Settings → Variables)로 넣는다. 비밀값은 아니다.
output "github_variables" {
  value = {
    AWS_REGION       = var.region
    AWS_ROLE_ARN     = aws_iam_role.github_deploy.arn
    WEB_BUCKET       = aws_s3_bucket.web.bucket
    ASSETS_BUCKET    = aws_s3_bucket.assets.bucket
    CF_DISTRIBUTION  = aws_cloudfront_distribution.site.id
    BACKEND_INSTANCE = aws_instance.backend.id
  }
}
