package org.lumiere.astrale.web;

import org.lumiere.astrale.textos.Textos;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** A edicao dos textos e as chaves da API. */
@Controller
public class AdminController {

    private final Textos textos;
    private final ChavesDeApi chaves;

    public AdminController(Textos textos, ChavesDeApi chaves) {
        this.textos = textos;
        this.chaves = chaves;
    }

    @GetMapping("/admin/entrar")
    String entrar() {
        return "admin/entrar";
    }

    @GetMapping("/admin")
    String inicio(Model model) {
        model.addAttribute("grupos", textos.porGrupo());
        return "admin/textos";
    }

    @GetMapping("/admin/textos/{chave}")
    String texto(@PathVariable String chave, Model model) {
        Textos.Definicao d = textos.definicao(chave);
        if (d == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Textos.Atual t = textos.atual(d);
        model.addAttribute("t", t);
        model.addAttribute("previa", org.lumiere.astrale.textos.Formatar.paraHtml(t.conteudo()));
        model.addAttribute("previaDoPadrao", org.lumiere.astrale.textos.Formatar.paraHtml(d.padrao()));
        return "admin/texto";
    }

    @PostMapping("/admin/textos/{chave}")
    String salvar(@PathVariable String chave, @RequestParam("conteudo") String conteudo, RedirectAttributes ra) {
        if (textos.definicao(chave) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        textos.salvar(chave, conteudo);
        ra.addFlashAttribute("aviso", "Texto salvo.");
        return "redirect:/admin/textos/" + chave;
    }

    @PostMapping("/admin/textos/{chave}/restaurar")
    String restaurar(@PathVariable String chave, RedirectAttributes ra) {
        textos.restaurar(chave);
        ra.addFlashAttribute("aviso", "O texto padrão voltou.");
        return "redirect:/admin/textos/" + chave;
    }

    @GetMapping("/admin/chaves")
    String chaves(Model model) {
        model.addAttribute("chaves", chaves.todas());
        return "admin/chaves";
    }

    @PostMapping("/admin/chaves")
    String criarChave(@RequestParam("nome") String nome, RedirectAttributes ra) {
        if (nome == null || nome.isBlank()) {
            ra.addFlashAttribute("erro", "Dê um nome à chave (quem vai usá-la).");
            return "redirect:/admin/chaves";
        }
        ra.addFlashAttribute("nova", chaves.criar(nome));
        ra.addFlashAttribute("novaNome", nome.strip());
        return "redirect:/admin/chaves";
    }

    @PostMapping("/admin/chaves/{id}/revogar")
    String revogar(@PathVariable long id, RedirectAttributes ra) {
        chaves.revogar(id);
        ra.addFlashAttribute("aviso", "Chave revogada.");
        return "redirect:/admin/chaves";
    }
}
