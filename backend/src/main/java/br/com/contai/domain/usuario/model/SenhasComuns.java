package br.com.contai.domain.usuario.model;

import java.util.Locale;
import java.util.Set;

/**
 * Senhas recusadas por serem as primeiras que um atacante testa (ADR 0029). Só entram senhas em
 * minúsculas e com 8 caracteres ou mais: as menores já caem no mínimo de {@link RegrasSenha}.
 */
final class SenhasComuns {

    // Blocos: sequências, teclado, inglês, "senha" e padrões de sistema, Brasil, o app e dinheiro
    static final Set<String> TODAS = Set.of("""
            12345678 123456789 1234567890 12345678910 123456789a 12345678a a12345678 a123456789 87654321
            987654321 0987654321 9876543210 01234567 012345678 0123456789 23456789 11223344 1122334455
            12341234 12344321 123123123 123321123 12312312 112233445566 11112222 12121212 10101010 13131313
            147258369 159753456 789456123 741852963 963852741 321654987 456789123 11111112 00000001
            abcdefgh abcdefghi abcd1234 1234abcd abc12345 abc123456 abcabcabc abc123abc aabbccdd a1b2c3d4
            a1b2c3d4e5 1a2b3c4d 1a2b3c4d5e

            qwertyui qwertyuiop qwerty12 qwerty123 qwerty1234 qwerty12345 qwerty123456 123qwerty 1234qwer
            qwer1234 asdfghjk asdfghjkl asdf1234 zxcvbnm1 zxcvbnm123 qazwsxedc 1qaz2wsx 1qaz2wsx3edc
            qazwsx123 1q2w3e4r 1q2w3e4r5t 1q2w3e4r5t6y q1w2e3r4 q1w2e3r4t5 zaq12wsx zaq1zaq1 qweasdzxc
            123qweasd qweqweqwe asdasdasd qwe12345 qwe123456 123456qwe asd12345 asdfasdf qwerty@123
            1qaz@wsx 1q2w3e4r@ asdf@123

            password password1 password12 password123 password1234 password@123 password! password1!
            passw0rd p@ssw0rd p@ssword p@ssw0rd1 passwords pass1234 pass12345 pass@123 pass@1234 iloveyou
            iloveyou1 iloveyou2 sunshine princess princess1 football football1 baseball basketball superman
            superman1 spiderman batman123 starwars pokemon1 pokemon123 dragon123 monkey123 michael1
            michelle jennifer jessica1 charlie1 trustno1 whatever welcome1 welcome123 welcome@123 letmein1
            letmein123 changeme changeme123 changeme@123 computer internet security samsung1 samsung123
            google123 facebook facebook1 instagram chocolate butterfly liverpool barcelona realmadrid
            chelsea1 arsenal1 master123 shadow123 killer123 freedom1 secret123 access123 login123 hello123
            hello1234 test1234 test12345 teste123 teste1234 teste@123 user1234 usuario123 usuario@123
            minecraft

            senha123 senha1234 senha12345 senha123456 senha12345678 senha@12 senha@123 senha@1234
            senha@12345 senha#123 senha123! senha123@ senha!123 senha_123 senha-123 senha.123 senha1234@
            senha@2024 senha@2025 senha@2026 senha@2027 senha2024 senha2025 senha2026 senha2027 123senha
            1234senha 12345senha s3nha123 s3nh@123 senhasenha senhaforte senhaforte123 senhasegura
            novasenha novasenha123 novasenha@123 minhasenha minhasenha1 minhasenha123 minhasenha@123
            suasenha asenha123 semsenha senhanova senhanova123 mudar123 mudar1234 mudar12345 mudar123456
            mudar@123 mudar@1234 mudar123! mudar2025 mudar2026 mudar@2026 mudeme123 mudesenha trocar123
            trocar@123 trocarsenha alterar123 acesso123 acesso@123 entrar123 entrar@123 padrao123 admin123
            admin1234 admin12345 admin@123 admin@1234 admin123! admin2026 adminadmin administrador
            administrator root1234 gerente123 empresa123 empresa@123 sistema123 trabalho123 cliente123

            brasil123 brasil1234 brasil@123 brasil10 brasil2014 brasil2022 brasil2024 brasil2025 brasil2026
            brasil@2026 brasileiro brasileira flamengo flamengo1 flamengo10 flamengo12 flamengo123
            flamengo@123 flamengo1981 flamengo2019 flamengo2025 corinthians corinthians1 corinthians123
            corinthians@123 corinthians1910 corinthians2012 timao123 timao1910 palmeiras palmeiras1
            palmeiras123 palmeiras@123 palmeiras1914 saopaulo saopaulo1 saopaulo123 saopaulo@123 saopaulofc
            santos123 santosfc vascodagama vasco123 vasco1898 gremio123 gremio1903 internacional inter123
            inter1909 cruzeiro cruzeiro1 cruzeiro123 cruzeiro@123 atletico atletico123 galo1234 botafogo
            botafogo1 botafogo123 fluminense fluminense1 fluminense123 bahia123 fortaleza fortaleza123
            futebol123 jesus123 jesus1234 jesus12345 jesus@123 jesuscristo jesuscristo1 jesusteamo jesus777
            deusefiel deusefiel1 deusefiel123 deus1234 deus12345 deus@123 deusnocomando deusmaior deuseamor
            deusebom deusteama deuspai123 meudeus123 gloriaadeus aleluia123 familia1 familia123 familia@123
            minhafamilia minhavida minhavida1 minhafilha meufilho teamo123 teamo1234 euteamo1 euteamo123
            amorzinho amor1234 amor12345 meuamor1 meuamor123 amoreterno amordaminhavida princesa princesa1
            princesa123 felicidade gatinha1 gatinha123 cachorro cachorro123 estrela123 borboleta chocolate1
            gabriel1 gabriel123 rafael123 lucas123 matheus1 matheus123 pedro123 joao1234 maria123 maria1234
            ana12345 juliana1 juliana123 fernanda fernanda1 fernanda123 camila123 amanda123 bruno123
            felipe123 gustavo1 gustavo123 rodrigo1 rodrigo123 leonardo carolina isabella beatriz1
            beatriz123 larissa1 larissa123 vitoria1 vitoria123 eduardo1 eduardo123 guilherme guilherme1
            mariana1 mariana123 patricia vanessa1 daniel123 leticia1 leticia123

            contai123 contai1234 contai12345 contai@123 contai@1234 contai123! contai2025 contai2026
            contai2027 contai@2026 contaicontai meucontai contaiapp financeiro financeiro123 financeiro@123
            financas123 dinheiro dinheiro1 dinheiro123 dinheiro@123 banco123 banco1234 conta1234 minhaconta
            minhaconta123
            """.strip().split("\\s+"));

    private SenhasComuns() {}

    /** Compara a senha inteira: "minha12345678" contém uma comum, mas não é igual a ela. */
    static boolean contem(String senha) {
        return TODAS.contains(senha.toLowerCase(Locale.ROOT));
    }
}
