package common

import (
	"encoding/base64"
	"strings"
	"testing"
)

func TestUnmarshalProfileProxySubscription(t *testing.T) {
	plain := "trojan://secret@example.com:443#Example\n"

	for name, data := range map[string][]byte{
		"plain":  []byte(plain),
		"base64": []byte(base64.StdEncoding.EncodeToString([]byte(plain))),
	} {
		t.Run(name, func(t *testing.T) {
			cfg, err := UnmarshalProfile(data)
			if err != nil {
				t.Fatal(err)
			}
			if len(cfg.Proxy) != 1 {
				t.Fatalf("proxy count = %d, want 1", len(cfg.Proxy))
			}
			proxy := cfg.Proxy[0]
			if proxy["name"] != "Example" || proxy["type"] != "trojan" ||
				proxy["server"] != "example.com" || proxy["port"] != "443" ||
				proxy["password"] != "secret" {
				t.Fatalf("unexpected proxy: %#v", proxy)
			}
			if len(cfg.Rule) != 1 || cfg.Rule[0] != "MATCH,GLOBAL" {
				t.Fatalf("rules = %#v, want MATCH,GLOBAL", cfg.Rule)
			}
			if len(cfg.ProxyGroup) != 1 || cfg.ProxyGroup[0]["name"] != "GLOBAL" ||
				cfg.ProxyGroup[0]["type"] != "select" {
				t.Fatalf("unexpected proxy groups: %#v", cfg.ProxyGroup)
			}
			groupProxies, ok := cfg.ProxyGroup[0]["proxies"].([]string)
			if !ok || len(groupProxies) != 2 || groupProxies[0] != "Example" || groupProxies[1] != "DIRECT" {
				t.Fatalf("group proxies = %#v, want [Example DIRECT]", cfg.ProxyGroup[0]["proxies"])
			}
		})
	}
}

func TestUnmarshalProfileKeepsYamlSupport(t *testing.T) {
	cfg, err := UnmarshalProfile([]byte("proxies:\n  - name: proxy\n    type: socks5\n    server: example.com\n    port: 1080\nrules:\n  - MATCH,DIRECT\n"))
	if err != nil {
		t.Fatal(err)
	}
	if len(cfg.Proxy) != 1 || cfg.Proxy[0]["name"] != "proxy" {
		t.Fatalf("unexpected proxies: %#v", cfg.Proxy)
	}
	if len(cfg.Rule) != 1 || cfg.Rule[0] != "MATCH,DIRECT" {
		t.Fatalf("unexpected rules: %#v", cfg.Rule)
	}
}

func TestUnmarshalProfileRejectsMalformedYaml(t *testing.T) {
	_, err := UnmarshalProfile([]byte("proxies: [\n"))
	if err == nil || !strings.Contains(err.Error(), "yaml") {
		t.Fatalf("error = %v, want YAML parse error", err)
	}
}
