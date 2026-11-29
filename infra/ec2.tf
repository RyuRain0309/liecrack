# 백엔드: EC2 한 대(게임이 서버 메모리에 있어 한 대여야 한다). 기본 VPC의 공개 서브넷, 고정 IP.
# SSH는 열지 않는다. 배포와 접속은 SSM(Session Manager / Run Command)으로 한다.

data "aws_vpc" "default" {
  default = true
}

data "aws_subnets" "default" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.default.id]
  }
  filter {
    name   = "default-for-az"
    values = ["true"]
  }
}

data "aws_ssm_parameter" "al2023_arm64" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-arm64"
}

# CloudFront가 원본에 요청할 때 쓰는 IP 목록(AWS 관리). 이 목록에서 온 요청만 8080을 받는다.
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

resource "aws_security_group" "backend" {
  name        = "${var.name}-backend"
  description = "CloudFront to backend 8080 only"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "CloudFront origin-facing"
    from_port       = 8080
    to_port         = 8080
    protocol        = "tcp"
    prefix_list_ids = [data.aws_ec2_managed_prefix_list.cloudfront.id]
  }

  egress {
    description = "GHCR pull, Anthropic API, SSM"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_instance" "backend" {
  ami                    = data.aws_ssm_parameter.al2023_arm64.value
  instance_type          = var.instance_type
  subnet_id              = sort(data.aws_subnets.default.ids)[0]
  vpc_security_group_ids = [aws_security_group.backend.id]
  iam_instance_profile   = aws_iam_instance_profile.backend.name

  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    region        = var.region
    image         = var.backend_image
    key_parameter = var.anthropic_key_parameter
  })
  user_data_replace_on_change = true

  metadata_options {
    http_tokens = "required" # IMDSv2만
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 20
    encrypted   = true
  }

  tags = { Name = "${var.name}-backend" }

  lifecycle {
    # 새 AMI가 나올 때마다 서버를 갈아엎지 않는다(바꾸려면 terraform apply -replace)
    ignore_changes = [ami]
  }
}

resource "aws_eip" "backend" {
  instance = aws_instance.backend.id
  domain   = "vpc"
  tags     = { Name = "${var.name}-backend" }
}
