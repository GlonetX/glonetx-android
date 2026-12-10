package common

import (
	"bytes"
	"strings"

	"github.com/metacubex/mihomo/common/convert"
)

// DecodeProxySubscription recognizes plain or Base64-encoded proxy URI lists.
// It returns the decoded text only when every non-empty line uses a supported
// proxy URI scheme, so malformed YAML is not mistaken for a subscription.
func DecodeProxySubscription(data []byte) ([]byte, bool) {
	data = bytes.TrimSpace(bytes.TrimPrefix(data, []byte{0xef, 0xbb, 0xbf}))
	if len(data) == 0 {
		return nil, false
	}

	if decoded, err := convert.TryDecodeBase64(string(data)); err == nil {
		data = bytes.TrimSpace(decoded)
	}

	found := false
	for _, rawLine := range bytes.Split(data, []byte{'\n'}) {
		line := strings.TrimSpace(string(rawLine))
		if line == "" {
			continue
		}

		scheme, _, ok := strings.Cut(line, "://")
		if !ok || !supportedProxyScheme(strings.ToLower(scheme)) {
			return nil, false
		}
		found = true
	}

	return data, found
}

func supportedProxyScheme(scheme string) bool {
	switch scheme {
	case "hysteria", "hysteria2", "hy2", "hysteria2+realm", "hy2+realm",
		"tuic", "trojan", "vless", "vmess", "ss", "ssr",
		"socks", "socks5", "socks5h", "http", "https", "anytls", "mierus":
		return true
	default:
		return false
	}
}
