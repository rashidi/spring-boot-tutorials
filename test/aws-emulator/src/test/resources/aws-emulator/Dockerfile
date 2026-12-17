ARG EMULATOR_VERSION=1.0.1295

FROM public.ecr.aws/amazonlinux/amazonlinux:2023-minimal
ARG EMULATOR_VERSION
RUN set -eux; \
    base="https://downloads.aws.com/aws-emulator/packages/aws-emulator/LTS"; \
    rpm="aws-emulator-${EMULATOR_VERSION}-1-$(uname -m).rpm"; \
    fingerprint="98BCF336A3BE53B734E967C52E5BF49BD940F624"; \
    curl -fsSLo "/tmp/${rpm}" "${base}/${rpm}"; \
    curl -fsSLo "/tmp/${rpm}.sig" "${base}/${rpm}.sig"; \
    curl -fsSLo /tmp/aws-emulator-key.asc "https://downloads.aws.com/keys/gpg/current.asc"; \
    gpg --batch --no-autostart --import /tmp/aws-emulator-key.asc; \
    gpg --batch --with-colons --fingerprint | grep -q "^fpr:::::::::${fingerprint}:"; \
    gpg --batch --verify "/tmp/${rpm}.sig" "/tmp/${rpm}"; \
    rpm -i "/tmp/${rpm}"; \
    rpm -q aws-emulator | grep -F "aws-emulator-${EMULATOR_VERSION}-"; \
    rm -rf "/tmp/${rpm}" "/tmp/${rpm}.sig" /tmp/aws-emulator-key.asc /root/.gnupg; \
    mkdir -p /home/emulator; \
    chown 1000 /home/emulator
USER 1000
ENV HOME=/home/emulator
EXPOSE 9297
ENTRYPOINT ["aws-emulator", "-b", "0.0.0.0"]
